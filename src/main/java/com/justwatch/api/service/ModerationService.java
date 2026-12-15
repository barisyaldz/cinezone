package com.justwatch.api.service;

import com.justwatch.api.exception.ForbiddenException;
import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;
import com.justwatch.api.model.BannedIp;
import com.justwatch.api.model.SanctionType;
import com.justwatch.api.model.User;
import com.justwatch.api.model.UserSanction;
import com.justwatch.api.repository.BannedIpRepository;
import com.justwatch.api.repository.LoginHistoryRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.UserSanctionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static com.justwatch.api.service.AuditService.detail;

/**
 * Kullanıcı yaptırımları: uyarı, yorum yasağı, mesaj yasağı, timeout (yorum + mesaj), ban ve IP banı.
 *
 * IP banı: hesap süresiz yasaklanır ve kullanıcının login_history'deki tüm IP adresleri
 * banned_ips'e yazılır. O adreslerden yeni hesap açılamaz, admin olmayan hesaplarla giriş
 * yapılamaz. Adminler IP banından etkilenmez: yerelde herkes 127.0.0.1'den geldiği için
 * aksi halde yöneticinin kendisi de dışarıda kalırdı.
 *
 * Yetki: kendine yaptırım uygulanamaz; site yöneticisine (SUPERADMIN) hiç uygulanamaz;
 * bir admine yalnızca site yöneticisi uygulayabilir (AdminUserService.updateStatus ile aynı kural).
 * Kontroller burada yapılır, controller'a güvenilmez.
 */
@Service
public class ModerationService {

    /** Süreli yaptırımda en uzun süre: 1.000.000 gün (dakika olarak int'e sığar, ~2.700 yıl). */
    static final int MAX_DURATION_DAYS = 1_000_000;
    static final int MAX_DURATION_MINUTES = MAX_DURATION_DAYS * 24 * 60;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private static final List<String> COMMENT_BLOCKING = List.of(SanctionType.COMMENT_BAN.name(), SanctionType.TIMEOUT.name());
    private static final List<String> MESSAGE_BLOCKING = List.of(SanctionType.MESSAGE_BAN.name(), SanctionType.TIMEOUT.name());
    private static final List<String> BANS = List.of(SanctionType.BAN.name(), SanctionType.IP_BAN.name());
    private static final List<String> RESTRICTIONS = Arrays.stream(SanctionType.values())
            .filter(SanctionType::isRestriction).map(Enum::name).toList();

    private final UserSanctionRepository sanctionRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final LoginHistoryRepository loginHistoryRepository;
    private final BannedIpRepository bannedIpRepository;
    private final EmailService emailService;
    private final BanCountdownService countdownService;
    private final AuditService auditService;
    private final Clock clock;

    @Autowired
    public ModerationService(UserSanctionRepository sanctionRepository,
                             UserRepository userRepository,
                             NotificationService notificationService,
                             LoginHistoryRepository loginHistoryRepository,
                             BannedIpRepository bannedIpRepository,
                             EmailService emailService,
                             BanCountdownService countdownService,
                             AuditService auditService) {
        this(sanctionRepository, userRepository, notificationService, loginHistoryRepository,
                bannedIpRepository, emailService, countdownService, auditService, Clock.systemDefaultZone());
    }

    ModerationService(UserSanctionRepository sanctionRepository,
                      UserRepository userRepository,
                      NotificationService notificationService,
                      LoginHistoryRepository loginHistoryRepository,
                      BannedIpRepository bannedIpRepository,
                      EmailService emailService,
                      BanCountdownService countdownService,
                      AuditService auditService,
                      Clock clock) {
        this.sanctionRepository = sanctionRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.loginHistoryRepository = loginHistoryRepository;
        this.bannedIpRepository = bannedIpRepository;
        this.emailService = emailService;
        this.countdownService = countdownService;
        this.auditService = auditService;
        this.clock = clock;
    }

    // ------------------------------------------------------------ kurallar

    /** Yorum ve yanıt yazmadan önce: yorum yasağı veya timeout varsa 403. */
    public void requireCanComment(Long userId) {
        firstActive(userId, COMMENT_BLOCKING).ifPresent(s -> {
            throw new ForbiddenException(blockedMessage(s, "yorum yapamazsın"));
        });
    }

    /** Mesaj göndermeden önce: mesaj yasağı veya timeout varsa 403. */
    public void requireCanMessage(Long userId) {
        firstActive(userId, MESSAGE_BLOCKING).ifPresent(s -> {
            throw new ForbiddenException(blockedMessage(s, "mesaj gönderemezsin"));
        });
    }

    /** Girişte: aktif ban varsa kullanıcıya gösterilecek mesaj. */
    public Optional<String> banMessage(Long userId) {
        return firstActive(userId, BANS).map(s -> {
            String until = s.getExpiresAt() == null
                    ? "Hesabınız süresiz olarak yasaklandı."
                    : "Hesabınız " + FMT.format(s.getExpiresAt()) + " tarihine kadar yasaklandı.";
            return s.getReason() != null ? until + " Sebep: " + s.getReason() : until;
        });
    }

    public static final String IP_BLOCKED_MESSAGE = "Bu IP adresinden giriş yapılması yasaklandı.";

    /** Kayıtta: yasaklı IP'den yeni hesap açılamaz. */
    public void requireCanRegisterFrom(String ip) {
        if (ip != null && sanctionRepository.isIpBanned(ip)) {
            throw new ForbiddenException("Bu IP adresinden yeni hesap oluşturulması yasaklandı.");
        }
    }

    /** Girişte: admin olmayan hesap yasaklı IP'den kullanılamaz. */
    public boolean isBlockedByIp(User user, String ip) {
        return ip != null && !isStaff(user) && sanctionRepository.isIpBanned(ip);
    }

    /** Kullanıcının kendi aktif kısıtlamaları (arayüzde yorum/mesaj alanını kilitlemek için). */
    public List<SanctionDto> activeFor(Long userId) {
        return sanctionRepository.findActive(userId, RESTRICTIONS, now()).stream()
                .map(s -> toDto(s, Map.of(), List.of()))
                .toList();
    }

    private Optional<UserSanction> firstActive(Long userId, List<String> types) {
        if (userId == null) return Optional.empty();
        // Sorgu süresizleri önce, sonra en geç biteni getirir: mesajda en uzun süre yazılır.
        return sanctionRepository.findActive(userId, types, now()).stream().findFirst();
    }

    private String blockedMessage(UserSanction s, String action) {
        String who = s.getType() == SanctionType.TIMEOUT ? "Susturulduğun için" : s.getType().getLabel() + " nedeniyle";
        String until = s.getExpiresAt() == null ? "süresiz olarak" : FMT.format(s.getExpiresAt()) + " tarihine kadar";
        return who + " " + until + " " + action + ".";
    }

    // ------------------------------------------------------------ yönetim

    /** Admin profil sayfası: kullanıcının yaptırım geçmişi ve çağıranın yaptırım uygulayıp uygulayamayacağı. */
    public ModerationOverview overview(Long callerId, Long userId) {
        User caller = requireUser(callerId, "Oturumdaki kullanıcı bulunamadı.");
        User user = requireUser(userId, "Kullanıcı bulunamadı.");
        List<UserSanction> all = sanctionRepository.findByUserIdOrderByCreatedAtDesc(userId);
        Map<Long, String> names = names(all);
        Map<Long, List<String>> ips = bannedIps(all);
        LocalDateTime now = now();
        return new ModerationOverview(user.getId(), user.getDisplayName(), user.getRole(),
                denialReason(caller, user) == null,
                all.stream().anyMatch(s -> BANS.contains(s.getType().name()) && s.isActiveAt(now)),
                all.stream().map(s -> toDto(s, names, ips.getOrDefault(s.getId(), List.of()))).toList());
    }

    public SanctionDto apply(Long callerId, Long userId, SanctionType type, String reason, Integer durationMinutes) {
        return apply(callerId, userId, type, reason, durationMinutes, null);
    }

    /**
     * @param message yöneticinin kullanıcıya mesajı (isteğe bağlı). Banda e-postada sebepten ayrı
     *                bir bölüm olarak gider; banlı kullanıcı siteye giremediği için e-posta tek kanaldır.
     */
    @Transactional
    public SanctionDto apply(Long callerId, Long userId, SanctionType type, String reason, Integer durationMinutes,
                             String message) {
        if (type == null) throw new IllegalArgumentException("Yaptırım türü seçilmelidir.");
        String cleanMessage = message == null || message.isBlank() ? null : message.trim();
        if (cleanMessage != null && cleanMessage.length() > 1000) {
            throw new IllegalArgumentException("Kullanıcıya mesaj en fazla 1000 karakter olabilir.");
        }
        String cleanReason = reason == null || reason.isBlank() ? null : reason.trim();
        if (cleanReason != null && cleanReason.length() > 500) {
            throw new IllegalArgumentException("Sebep en fazla 500 karakter olabilir.");
        }
        if (type == SanctionType.WARNING && (cleanReason == null || cleanReason.length() < 5)) {
            throw new IllegalArgumentException("Uyarı mesajı en az 5 karakter olmalıdır.");
        }
        if (durationMinutes != null && (durationMinutes < 1 || durationMinutes > MAX_DURATION_MINUTES)) {
            throw new IllegalArgumentException("Süre 1 dakika ile 1.000.000 gün arasında olmalıdır; daha uzunu için süresiz seçin.");
        }

        User caller = requireUser(callerId, "Oturumdaki kullanıcı bulunamadı.");
        User user = requireUser(userId, "Kullanıcı bulunamadı.");
        String denied = denialReason(caller, user);
        if (denied != null) throw new ForbiddenException(denied);

        List<String> ips = List.of();
        if (type == SanctionType.IP_BAN) {
            ips = loginHistoryRepository.findDistinctIpsByUserId(userId);
            if (ips.isEmpty()) {
                throw new IllegalArgumentException("Bu kullanıcının kayıtlı bir giriş IP adresi yok; hesap banı kullanın.");
            }
        }

        LocalDateTime now = now();
        // Uyarının süresi yoktur; IP banı her zaman süresizdir.
        LocalDateTime expiresAt = type == SanctionType.WARNING || type == SanctionType.IP_BAN || durationMinutes == null
                ? null : now.plusMinutes(durationMinutes);
        UserSanction sanction = new UserSanction(userId, type, cleanReason, callerId, now, expiresAt);
        sanction.setUserMessage(cleanMessage);
        UserSanction saved = sanctionRepository.save(sanction);
        for (String ip : ips) {
            bannedIpRepository.save(new BannedIp(ip, saved.getId(), now));
        }

        notificationService.create(userId, notificationType(type), notificationTitle(type),
                notificationMessage(type, cleanReason, expiresAt), saved.getId());
        if (BANS.contains(type.name())) {
            // Async: e-posta gitmese de ban geçerlidir; hata EmailService'te loglanır.
            emailService.sendBanEmail(user.getEmail(), user.getDisplayName(), type == SanctionType.IP_BAN,
                    cleanReason, cleanMessage, expiresAt, saved.getId(),
                    saved.getId() == null ? null : countdownService.sign(saved.getId()));
        }
        auditService.record(AuditAction.SANCTION_APPLY, AuditTarget.user(user), detail("Yaptırım", type.getLabel()),
                type == SanctionType.WARNING ? null
                        : detail("Bitiş", expiresAt == null ? "Süresiz" : FMT.format(expiresAt)),
                detail("Sebep", cleanReason), detail("Kullanıcıya mesaj", cleanMessage),
                detail("Yasaklanan IP", String.join(", ", ips)));
        return toDto(saved, Map.of(callerId, caller.getDisplayName()), ips);
    }

    public SanctionDto revoke(Long callerId, Long sanctionId) {
        return revoke(callerId, sanctionId, null);
    }

    /**
     * @param message kaldıran yöneticinin kullanıcıya mesajı (isteğe bağlı). Ban kaldırılınca
     *                "Hesabınız aktif edildi" e-postasında ayrı bölüm olarak gider.
     */
    @Transactional
    public SanctionDto revoke(Long callerId, Long sanctionId, String message) {
        String cleanMessage = message == null || message.isBlank() ? null : message.trim();
        if (cleanMessage != null && cleanMessage.length() > 1000) {
            throw new IllegalArgumentException("Kullanıcıya mesaj en fazla 1000 karakter olabilir.");
        }
        UserSanction s = sanctionRepository.findById(sanctionId)
                .orElseThrow(() -> new NotFoundException("Yaptırım bulunamadı."));
        User caller = requireUser(callerId, "Oturumdaki kullanıcı bulunamadı.");
        User user = requireUser(s.getUserId(), "Kullanıcı bulunamadı.");
        String denied = denialReason(caller, user);
        if (denied != null) throw new ForbiddenException(denied);

        LocalDateTime now = now();
        if (!s.isActiveAt(now)) throw new IllegalArgumentException("Bu yaptırım zaten aktif değil.");
        s.revoke(callerId, now, cleanMessage);
        sanctionRepository.save(s);
        auditService.record(AuditAction.SANCTION_REVOKE, AuditTarget.user(user), detail("Yaptırım", s.getType().getLabel()),
                detail("Uygulanma", FMT.format(s.getCreatedAt())),
                detail("Bitecekti", s.getExpiresAt() == null ? "Süresiz" : FMT.format(s.getExpiresAt())),
                detail("Uygulama sebebi", s.getReason()), detail("Kullanıcıya mesaj", cleanMessage));
        String lifted = "Hesabındaki " + s.getType().getLabel().toLowerCase(Locale.forLanguageTag("tr"))
                + " bir yönetici tarafından kaldırıldı.";
        notificationService.create(s.getUserId(), "MODERATION_LIFTED", s.getType().getLabel() + " kaldırıldı",
                cleanMessage == null ? lifted : lifted + " Mesaj: " + cleanMessage, s.getId());
        if (BANS.contains(s.getType().name()) && sanctionRepository.findActive(s.getUserId(), BANS, now).isEmpty()) {
            // Başka aktif banı kalmadıysa: artık giriş yapabileceğini e-postayla bildir.
            emailService.sendBanLiftedEmail(user.getEmail(), user.getDisplayName(), cleanMessage);
        }
        return toDto(s, names(List.of(s)), bannedIps(List.of(s)).getOrDefault(s.getId(), List.of()));
    }

    /**
     * Admin "Yaptırımlar" sayfası.
     * filter: "bans" = aktif hesap ve IP banları (varsayılan), "active" = tüm aktif kısıtlamalar,
     * "all" = uyarılar ve kaldırılanlar dahil tüm geçmiş.
     */
    public Page<SanctionListItem> list(Long callerId, String filter, String query, int page, int size) {
        User caller = requireUser(callerId, "Oturumdaki kullanıcı bulunamadı.");
        String f = filter == null ? "bans" : filter;
        List<String> types = switch (f) {
            case "active" -> RESTRICTIONS;
            case "all" -> Arrays.stream(SanctionType.values()).map(Enum::name).toList();
            default -> BANS;
        };
        String q = query == null ? "" : query.trim().toLowerCase(Locale.forLanguageTag("tr"));
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        Page<UserSanction> result = sanctionRepository.search(types, !"all".equals(f), q, now(), pageable);

        List<UserSanction> rows = result.getContent();
        Map<Long, String> names = names(rows);
        Map<Long, List<String>> ips = bannedIps(rows);
        Map<Long, User> users = new HashMap<>();
        if (!rows.isEmpty()) {
            userRepository.findAllById(rows.stream().map(UserSanction::getUserId).collect(java.util.stream.Collectors.toSet()))
                    .forEach(u -> users.put(u.getId(), u));
        }
        return result.map(s -> {
            User u = users.get(s.getUserId());
            boolean canRevoke = u != null && s.isActiveAt(now()) && denialReason(caller, u) == null;
            return new SanctionListItem(toDto(s, names, ips.getOrDefault(s.getId(), List.of())),
                    s.getUserId(), u != null ? u.getDisplayName() : "Silinmiş kullanıcı",
                    u != null ? u.getEmail() : null, u != null ? u.getAvatarUrl() : null,
                    u != null ? u.getRole() : null, canRevoke);
        });
    }

    /** Admin kullanıcı listesindeki "Banlı" rozeti için. */
    public Set<Long> bannedUserIds(Collection<Long> userIds) {
        if (userIds.isEmpty()) return Set.of();
        return new HashSet<>(sanctionRepository.findBannedUserIds(userIds, now()));
    }

    private static boolean isStaff(User user) {
        return "ADMIN".equals(user.getRole()) || "SUPERADMIN".equals(user.getRole());
    }

    /** null: izin var; değilse neden reddedildiği. */
    private static String denialReason(User caller, User target) {
        if (caller.getId().equals(target.getId())) return "Kendinize yaptırım uygulayamazsınız.";
        if ("SUPERADMIN".equals(target.getRole())) return "Site yöneticisine yaptırım uygulanamaz.";
        if ("ADMIN".equals(target.getRole()) && !"SUPERADMIN".equals(caller.getRole())) {
            return "Bir admine yalnızca site yöneticisi yaptırım uygulayabilir.";
        }
        return null;
    }

    private static String notificationType(SanctionType type) {
        return type == SanctionType.WARNING ? "MODERATION_WARNING" : "MODERATION_RESTRICTION";
    }

    private static String notificationTitle(SanctionType type) {
        return switch (type) {
            case WARNING -> "Yöneticiden uyarı";
            case COMMENT_BAN -> "Yorum yapman kısıtlandı";
            case MESSAGE_BAN -> "Mesaj göndermen kısıtlandı";
            case TIMEOUT -> "Susturuldun";
            case BAN, IP_BAN -> "Hesabın yasaklandı";
        };
    }

    private static String notificationMessage(SanctionType type, String reason, LocalDateTime expiresAt) {
        if (type == SanctionType.WARNING) return reason;
        String scope = switch (type) {
            case COMMENT_BAN -> "Yorum ve yanıt yazamazsın";
            case MESSAGE_BAN -> "Özel mesaj gönderemezsin";
            case TIMEOUT -> "Yorum yazamaz ve mesaj gönderemezsin";
            default -> "Hesabına giriş yapamazsın";
        };
        String until = expiresAt == null ? " (süresiz)." : " (" + FMT.format(expiresAt) + " tarihine kadar).";
        return scope + until + (reason != null ? " Sebep: " + reason : "");
    }

    // ------------------------------------------------------------ yardımcılar

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private User requireUser(Long id, String message) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException(message));
    }

    private Map<Long, String> names(List<UserSanction> sanctions) {
        Set<Long> ids = new HashSet<>();
        for (UserSanction s : sanctions) {
            ids.add(s.getCreatedBy());
            if (s.getRevokedBy() != null) ids.add(s.getRevokedBy());
        }
        Map<Long, String> out = new HashMap<>();
        if (!ids.isEmpty()) userRepository.findAllById(ids).forEach(u -> out.put(u.getId(), u.getDisplayName()));
        return out;
    }

    /** IP banı yaptırımlarının yasakladığı adresler, yaptırım id'sine göre. */
    private Map<Long, List<String>> bannedIps(List<UserSanction> sanctions) {
        List<Long> ids = sanctions.stream().filter(s -> s.getType() == SanctionType.IP_BAN).map(UserSanction::getId).toList();
        Map<Long, List<String>> out = new HashMap<>();
        if (ids.isEmpty()) return out;
        bannedIpRepository.findBySanctionIdIn(ids)
                .forEach(b -> out.computeIfAbsent(b.getSanctionId(), k -> new ArrayList<>()).add(b.getIpAddress()));
        return out;
    }

    private SanctionDto toDto(UserSanction s, Map<Long, String> names, List<String> ips) {
        return new SanctionDto(s.getId(), s.getType().name(), s.getType().getLabel(), s.getReason(),
                s.getCreatedAt(), s.getExpiresAt(), s.getRevokedAt(), s.isActiveAt(now()),
                names.get(s.getCreatedBy()), s.getRevokedBy() == null ? null : names.get(s.getRevokedBy()), ips,
                s.getUserMessage(), s.getRevokeMessage());
    }

    /**
     * ips: yalnız IP banında dolu; yasaklanan adresler. userMessage: uygulayan yöneticinin kullanıcıya mesajı.
     * revokeMessage: kaldıran yöneticinin kullanıcıya mesajı.
     */
    public record SanctionDto(Long id, String type, String typeLabel, String reason,
                              LocalDateTime createdAt, LocalDateTime expiresAt, LocalDateTime revokedAt,
                              boolean active, String createdByName, String revokedByName, List<String> ips,
                              String userMessage, String revokeMessage) {}

    public record SanctionListItem(SanctionDto sanction, Long userId, String displayName, String email,
                                   String avatarUrl, String role, boolean canRevoke) {}

    public record ModerationOverview(Long userId, String displayName, String role, boolean canModerate,
                                     boolean banned, List<SanctionDto> sanctions) {}
}
