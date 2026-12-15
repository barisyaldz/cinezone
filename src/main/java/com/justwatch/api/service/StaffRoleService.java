package com.justwatch.api.service;

import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;
import static com.justwatch.api.service.AuditService.change;
import static com.justwatch.api.service.AuditService.detail;

import com.justwatch.api.dto.SupportDtos.StaffDto;
import com.justwatch.api.dto.SupportDtos.StaffRoleDto;
import com.justwatch.api.exception.ForbiddenException;
import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.*;
import com.justwatch.api.repository.StaffRoleRepository;
import com.justwatch.api.repository.StaffSupportCategoryRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.UserStaffRoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Ekip unvanları (Discord rolleri gibi) ve destek yönlendirmesindeki karşılıkları.
 *
 * Kurallar:
 *  - Unvanı yalnızca site yöneticisi (SUPERADMIN) oluşturur, düzenler, dağıtır.
 *  - Unvan yalnızca ekip üyelerine (ADMIN / SUPERADMIN) verilebilir. Rolü USER'a düşürülen
 *    kişinin unvanı kayıtta kalsa da hiçbir yerde sayılmaz.
 *  - Bir kişinin baktığı kategoriler = taşıdığı unvanların kategorilerinin birleşimi.
 */
@Service
public class StaffRoleService {

    private static final Logger log = LoggerFactory.getLogger(StaffRoleService.class);
    private static final Pattern COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");
    static final Set<String> STAFF_ROLES = Set.of("ADMIN", "SUPERADMIN");

    private final StaffRoleRepository roleRepository;
    private final UserStaffRoleRepository assignmentRepository;
    private final UserRepository userRepository;
    private final StaffSupportCategoryRepository legacyCategoryRepository;
    private final AuditService auditService;

    public StaffRoleService(StaffRoleRepository roleRepository,
                            UserStaffRoleRepository assignmentRepository,
                            UserRepository userRepository,
                            StaffSupportCategoryRepository legacyCategoryRepository,
                            AuditService auditService) {
        this.roleRepository = roleRepository;
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
        this.legacyCategoryRepository = legacyCategoryRepository;
        this.auditService = auditService;
    }

    // ------------------------------------------------------------ yönlendirme

    /** Kişinin unvanlarıyla baktığı kategoriler. Ekip üyesi değilse boş. */
    public Set<SupportCategory> categoriesOf(User user) {
        Set<SupportCategory> out = EnumSet.noneOf(SupportCategory.class);
        if (user == null || !STAFF_ROLES.contains(user.getRole())) return out;
        rolesOf(user.getId()).forEach(r -> out.addAll(r.getCategorySet()));
        return out;
    }

    /** Bu kategoriye bakan bir unvanı taşıyan kullanıcıların id'leri (rolü henüz kontrol edilmemiş). */
    public Set<Long> userIdsCovering(SupportCategory category) {
        List<Long> roleIds = roleRepository.findAll().stream().filter(r -> r.covers(category)).map(StaffRole::getId).toList();
        if (roleIds.isEmpty()) return Set.of();
        Set<Long> ids = new LinkedHashSet<>();
        assignmentRepository.findByRoleIdIn(roleIds).forEach(a -> ids.add(a.getUserId()));
        return ids;
    }

    /** Destek yazışmasında ekip üyesinin adının yanına yazılacak unvan, örn. "Moderasyon Ekibi". */
    public Optional<String> teamLabel(Long userId, SupportCategory category) {
        return rolesOf(userId).stream().filter(r -> r.covers(category)).map(StaffRole::getName).findFirst();
    }

    private List<StaffRole> rolesOf(Long userId) {
        List<Long> roleIds = assignmentRepository.findByUserId(userId).stream().map(UserStaffRole::getRoleId).toList();
        if (roleIds.isEmpty()) return List.of();
        return roleRepository.findAllById(roleIds).stream()
                .sorted(Comparator.comparing(StaffRole::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    // ------------------------------------------------------------ yönetim (site yöneticisi)

    /** Unvan listesi: her ekip üyesi görebilir (kimin neye baktığını bilmek işe yarar). */
    public List<StaffRoleDto> roles(Long callerId) {
        requireStaff(callerId);
        List<StaffRole> roles = roleRepository.findAllByOrderByNameAsc();
        Map<Long, Integer> counts = new HashMap<>();
        Set<Long> staffIds = new HashSet<>(userRepository.findIdsByRoleIn(STAFF_ROLES));
        if (!roles.isEmpty()) {
            assignmentRepository.findByRoleIdIn(roles.stream().map(StaffRole::getId).toList()).stream()
                    .filter(a -> staffIds.contains(a.getUserId()))
                    .forEach(a -> counts.merge(a.getRoleId(), 1, Integer::sum));
        }
        return roles.stream().map(r -> toDto(r, counts.getOrDefault(r.getId(), 0))).toList();
    }

    @Transactional
    public StaffRoleDto create(Long callerId, String name, String color, String emoji, List<SupportCategory> categories) {
        requireSuperAdmin(callerId);
        String cleanName = validName(name);
        if (roleRepository.existsByNameIgnoreCase(cleanName)) {
            throw new IllegalArgumentException("Bu isimde bir ekip unvanı zaten var.");
        }
        StaffRole role = new StaffRole(cleanName, validColor(color), cleanEmoji(emoji), validCategories(categories));
        role = roleRepository.save(role);
        auditService.record(AuditAction.STAFF_ROLE_CREATE, AuditTarget.of("STAFF_ROLE", role.getId(), cleanName),
                detail("Baktığı konular", labels(role)));
        return toDto(role, 0);
    }

    @Transactional
    public StaffRoleDto update(Long callerId, Long roleId, String name, String color, String emoji, List<SupportCategory> categories) {
        requireSuperAdmin(callerId);
        StaffRole role = roleRepository.findById(roleId).orElseThrow(() -> new NotFoundException("Ekip unvanı bulunamadı."));
        String cleanName = validName(name);
        if (roleRepository.existsByNameIgnoreCaseAndIdNot(cleanName, roleId)) {
            throw new IllegalArgumentException("Bu isimde bir ekip unvanı zaten var.");
        }
        String oldName = role.getName();
        String oldLabels = labels(role);
        role.setName(cleanName);
        role.setColor(validColor(color));
        role.setEmoji(cleanEmoji(emoji));
        role.setCategorySet(validCategories(categories));
        roleRepository.save(role);
        auditService.record(AuditAction.STAFF_ROLE_UPDATE, AuditTarget.of("STAFF_ROLE", roleId, cleanName),
                change("Ad", oldName, cleanName), change("Baktığı konular", oldLabels, labels(role)));
        return toDto(role, assignmentRepository.findByRoleIdIn(List.of(roleId)).size());
    }

    @Transactional
    public void delete(Long callerId, Long roleId) {
        requireSuperAdmin(callerId);
        StaffRole role = roleRepository.findById(roleId).orElseThrow(() -> new NotFoundException("Ekip unvanı bulunamadı."));
        auditService.record(AuditAction.STAFF_ROLE_DELETE, AuditTarget.of("STAFF_ROLE", roleId, role.getName()),
                detail("Baktığı konular", labels(role)));
        assignmentRepository.deleteByRoleId(roleId);
        roleRepository.deleteById(roleId);
    }

    /** Site yöneticisi ekranı: tüm ekip üyeleri ve taşıdıkları unvanlar. */
    public List<StaffDto> staffMembers(Long callerId) {
        requireSuperAdmin(callerId);
        List<User> staff = new ArrayList<>();
        staff.addAll(userRepository.findAllByRole("SUPERADMIN"));
        staff.addAll(userRepository.findAllByRole("ADMIN"));
        Map<Long, List<Long>> roles = new HashMap<>();
        if (!staff.isEmpty()) {
            assignmentRepository.findByUserIdIn(staff.stream().map(User::getId).toList())
                    .forEach(a -> roles.computeIfAbsent(a.getUserId(), k -> new ArrayList<>()).add(a.getRoleId()));
        }
        return staff.stream()
                .sorted(Comparator.comparing((User u) -> !"SUPERADMIN".equals(u.getRole()))
                        .thenComparing(User::getDisplayName, String.CASE_INSENSITIVE_ORDER))
                .map(u -> new StaffDto(u.getId(), u.getDisplayName(), u.getEmail(), u.getRole(),
                        roles.getOrDefault(u.getId(), List.of())))
                .toList();
    }

    @Transactional
    public StaffDto setUserRoles(Long callerId, Long userId, List<Long> roleIds) {
        requireSuperAdmin(callerId);
        User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));
        if (!STAFF_ROLES.contains(user.getRole())) {
            throw new IllegalArgumentException("Ekip unvanı yalnızca admin ve site yöneticilerine verilebilir.");
        }
        Set<Long> unique = new LinkedHashSet<>(roleIds == null ? List.of() : roleIds);
        List<StaffRole> roles = roleRepository.findAllById(unique);
        if (roles.size() != unique.size()) {
            throw new NotFoundException("Ekip unvanı bulunamadı.");
        }
        auditService.record(AuditAction.STAFF_ROLE_ASSIGN, AuditTarget.user(user),
                change("Ekip unvanları", names(rolesOf(userId)), names(roles)));
        assignmentRepository.deleteByUserId(userId);
        assignmentRepository.saveAll(unique.stream().map(id -> new UserStaffRole(userId, id)).toList());
        return new StaffDto(user.getId(), user.getDisplayName(), user.getEmail(), user.getRole(), List.copyOf(unique));
    }

    // ------------------------------------------------------------ ilk kurulum

    /**
     * İlk açılışta varsayılan unvanları oluşturur ve eski "admin başına kategori" atamalarını
     * (staff_support_categories) bu unvanlara taşır: bir admin eskiden PAYMENT'a bakıyorsa
     * artık "Ödeme Ekibi" unvanını taşır. Unvan tablosu doluysa hiçbir şey yapmaz.
     */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedDefaults() {
        if (roleRepository.count() > 0) return;
        List<StaffRole> defaults = roleRepository.saveAll(List.of(
                new StaffRole("Moderasyon Ekibi", "#ef4444", "🔨", List.of(SupportCategory.BAN_APPEAL, SupportCategory.COMMUNITY)),
                new StaffRole("Hesap Ekibi", "#3b82f6", "👤", List.of(SupportCategory.ACCOUNT)),
                new StaffRole("Ödeme Ekibi", "#10b981", "💳", List.of(SupportCategory.PAYMENT)),
                new StaffRole("İçerik Ekibi", "#f59e0b", "🎬", List.of(SupportCategory.CONTENT)),
                new StaffRole("Teknik Ekip", "#8b5cf6", "🛠️", List.of(SupportCategory.TECHNICAL)),
                new StaffRole("Genel Destek", "#6b7280", "💬", List.of(SupportCategory.SUGGESTION, SupportCategory.OTHER))
        ));
        Set<String> migrated = new HashSet<>();
        for (StaffSupportCategory old : legacyCategoryRepository.findAll()) {
            for (StaffRole r : defaults) {
                if (r.covers(old.getCategory()) && migrated.add(old.getUserId() + ":" + r.getId())) {
                    assignmentRepository.save(new UserStaffRole(old.getUserId(), r.getId()));
                }
            }
        }
        log.info("Varsayılan ekip unvanları oluşturuldu; {} eski kategori ataması taşındı.", migrated.size());
    }

    // ------------------------------------------------------------ yardımcılar

    private static String validName(String name) {
        String n = name == null ? "" : name.trim();
        if (n.length() < 2 || n.length() > 40) throw new IllegalArgumentException("Unvan adı 2-40 karakter olmalıdır.");
        return n;
    }

    private static String validColor(String color) {
        if (color == null || !COLOR.matcher(color.trim()).matches()) {
            throw new IllegalArgumentException("Renk #rrggbb biçiminde olmalıdır.");
        }
        return color.trim().toLowerCase(Locale.ROOT);
    }

    private static String cleanEmoji(String emoji) {
        if (emoji == null || emoji.isBlank()) return null;
        String e = emoji.trim();
        if (e.length() > 16) throw new IllegalArgumentException("Emoji en fazla 16 karakter olabilir.");
        return e;
    }

    private static List<SupportCategory> validCategories(List<SupportCategory> categories) {
        if (categories == null || categories.stream().noneMatch(Objects::nonNull)) {
            throw new IllegalArgumentException("Unvan en az bir destek kategorisinden sorumlu olmalıdır.");
        }
        return categories.stream().filter(Objects::nonNull).toList();
    }

    private void requireStaff(Long userId) {
        User u = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));
        if (!STAFF_ROLES.contains(u.getRole())) throw new ForbiddenException("Bu işlem için yetkiniz yok.");
    }

    private void requireSuperAdmin(Long userId) {
        User u = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));
        if (!"SUPERADMIN".equals(u.getRole())) throw new ForbiddenException("Bu işlemi yalnızca site yöneticisi yapabilir.");
    }

    private static String names(List<StaffRole> roles) {
        return roles.stream().map(StaffRole::getName).sorted().collect(java.util.stream.Collectors.joining(", "));
    }

    private static String labels(StaffRole role) {
        return Arrays.stream(SupportCategory.values()).filter(role::covers).map(SupportCategory::getLabel)
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private static StaffRoleDto toDto(StaffRole r, int memberCount) {
        return new StaffRoleDto(r.getId(), r.getName(), r.getColor(), r.getEmoji(),
                r.getCategorySet().stream().map(Enum::name).toList(), memberCount);
    }
}
