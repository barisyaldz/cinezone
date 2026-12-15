package com.justwatch.api.service;

import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.exception.UnauthorizedException;
import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditLog;
import com.justwatch.api.model.AuditTarget;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.AuditLogRepository;
import com.justwatch.api.security.ClientIpResolver;
import com.justwatch.api.security.CurrentUserService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Yönetici işlem geçmişi. record() işlemi yapan servisin içinden, aynı veritabanı işleminde çağrılır:
 * işlem geri alınırsa kaydı da geri alınır, kayıt yazılamazsa işlem de yapılmaz.
 *
 * Yeni bir yönetici işlemi eklenince servisinde record() çağrılmalıdır; unutulursa
 * AuditFallbackConfig ayrıntısız bir "Diğer işlem" kaydı yazar.
 */
@Service
public class AuditService {

    /** Bu istekte kayıt yazıldı (AuditFallbackConfig ikinci kez yazmasın). */
    public static final String REQUEST_AUDITED_ATTRIBUTE = "com.justwatch.api.audited";
    private static final int MAX_VALUE = 500;

    private final AuditLogRepository repository;
    private final CurrentUserService currentUserService;

    @Value("${app.trust-proxy:false}")
    private boolean trustProxy;

    public AuditService(AuditLogRepository repository, CurrentUserService currentUserService) {
        this.repository = repository;
        this.currentUserService = currentUserService;
    }

    /** @param lines {@link #detail} ve {@link #change} çıktıları; null olanlar atlanır */
    public void record(AuditAction action, AuditTarget target, String... lines) {
        save(currentActor(), action, target, currentIp(), lines);
    }

    /** Giriş sırasında oturum henüz yoktur; yapan kişi açıkça verilir. */
    public void recordLogin(User admin, String ip, String device, boolean twoFactorPassed) {
        save(admin, AuditAction.ADMIN_LOGIN, null, ip, detail("Cihaz", device),
                detail("E-posta kodu", twoFactorPassed ? "Doğrulandı" : "İstenmedi"));
    }

    private void save(User actor, AuditAction action, AuditTarget target, String ip, String... lines) {
        List<String> kept = Arrays.stream(lines).filter(Objects::nonNull).toList();
        repository.save(new AuditLog(actor, action, target, kept.isEmpty() ? null : String.join("\n", kept),
                ip, LocalDateTime.now()));
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        if (request != null) request.setAttribute(REQUEST_AUDITED_ATTRIBUTE, true, RequestAttributes.SCOPE_REQUEST);
    }

    /** "Alan: değer"; değer boşsa null. */
    public static String detail(String field, Object value) {
        String text = text(value);
        return text == null ? null : field + ": " + text;
    }

    /** "Alan: eski → yeni"; değişmediyse null. */
    public static String change(String field, Object before, Object after) {
        String from = text(before);
        String to = text(after);
        if (Objects.equals(from, to)) return null;
        return field + ": " + (from == null ? "(boş)" : from) + " → " + (to == null ? "(boş)" : to);
    }

    private static String text(Object value) {
        if (value == null) return null;
        String s = value.toString().strip().replaceAll("\\s*\\R\\s*", " "); // bir ayrıntı bir satırdır
        if (s.isEmpty()) return null;
        return s.length() <= MAX_VALUE ? s : s.substring(0, MAX_VALUE - 1) + "…";
    }

    private User currentActor() {
        try {
            return currentUserService.getCurrentUser();
        } catch (UnauthorizedException | NotFoundException e) {
            return null; // zamanlanmış iş
        }
    }

    private String currentIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? ClientIpResolver.resolve(attributes.getRequest(), trustProxy) : null;
    }

    // ------------------------------------------------------------ okuma

    /**
     * @param subjectUserId yalnız bu kullanıcıyı etkileyen işlemler; null = hepsi
     * @param query         yönetici adı, hedef ve ayrıntılarda aranır
     */
    public Page<AuditDto> search(AuditAction.Group group, Long actorId, Long subjectUserId, String query,
                                 LocalDate from, LocalDate to, int page, int size) {
        Specification<AuditLog> spec = (root, cq, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (group != null) {
                all.add(root.get("action").in(Arrays.stream(AuditAction.values())
                        .filter(a -> a.getGroup() == group).map(Enum::name).toList()));
            }
            if (actorId != null) all.add(cb.equal(root.get("actorId"), actorId));
            if (subjectUserId != null) all.add(cb.equal(root.get("subjectUserId"), subjectUserId));
            if (from != null) all.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from.atStartOfDay()));
            if (to != null) all.add(cb.lessThan(root.get("createdAt"), to.plusDays(1).atStartOfDay()));
            if (query != null && !query.isBlank()) {
                String like = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
                all.add(cb.or(cb.like(cb.lower(root.get("actorName")), like),
                        cb.like(cb.lower(root.get("actorEmail")), like),
                        cb.like(cb.lower(root.get("targetLabel")), like),
                        cb.like(cb.lower(root.get("details")), like)));
            }
            return cb.and(all.toArray(new Predicate[0]));
        };
        return repository.findAll(spec, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "id"))).map(AuditService::toDto);
    }

    /** Süzgeçler: işlem grupları ve işlem yapmış yöneticiler. */
    public Filters filters() {
        List<Long> lastIds = repository.findLastEntryPerActor().stream().map(row -> (Long) row[1]).toList();
        List<Option> actors = repository.findAllById(lastIds).stream()
                .map(a -> new Option(String.valueOf(a.getActorId()), a.getActorName()))
                .sorted((a, b) -> a.label().compareToIgnoreCase(b.label())).toList();
        return new Filters(Arrays.stream(AuditAction.Group.values()).map(g -> new Option(g.name(), g.getLabel())).toList(),
                actors);
    }

    private static AuditDto toDto(AuditLog a) {
        AuditAction action = Arrays.stream(AuditAction.values()).filter(x -> x.name().equals(a.getAction()))
                .findFirst().orElse(AuditAction.OTHER);
        return new AuditDto(a.getId(), a.getActorId(), a.getActorName(), a.getActorEmail(), a.getActorRole(),
                a.getAction(), action.getLabel(), action.getGroup().name(), action.getGroup().getLabel(),
                a.getTargetType(), a.getTargetId(), a.getTargetLabel(), a.getSubjectUserId(),
                a.getDetails() == null ? List.of() : List.of(a.getDetails().split("\n")),
                a.getIpAddress(), a.getCreatedAt());
    }

    public record Option(String value, String label) {}

    public record Filters(List<Option> groups, List<Option> actors) {}

    public record AuditDto(Long id, Long actorId, String actorName, String actorEmail, String actorRole,
                           String action, String actionLabel, String group, String groupLabel,
                           String targetType, Long targetId, String targetLabel, Long subjectUserId,
                           List<String> details, String ipAddress, LocalDateTime createdAt) {}
}
