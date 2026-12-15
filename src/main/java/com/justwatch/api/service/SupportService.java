package com.justwatch.api.service;

import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;

import com.justwatch.api.dto.SupportDtos.CategoryDto;
import com.justwatch.api.dto.SupportDtos.MessageDto;
import com.justwatch.api.dto.SupportDtos.TicketDetailDto;
import com.justwatch.api.dto.SupportDtos.TicketDto;
import com.justwatch.api.exception.ForbiddenException;
import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.*;
import com.justwatch.api.repository.SupportTicketMessageRepository;
import com.justwatch.api.repository.SupportTicketRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.UserSanctionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Destek talebi sistemi.
 *
 * Yönlendirme kuralları:
 *  - Yeni talep yalnızca o kategoriye bakan ekip unvanını (StaffRole) taşıyan admin ve
 *    site yöneticilerine bildirilir; herkese değil. Kimse bakmıyorsa site yöneticilerine,
 *    site yöneticisi de yoksa tüm adminlere düşer: talep sahipsiz kalmaz.
 *  - SUPERADMIN tüm talepleri görebilir (denetim); ADMIN yalnızca unvanlarının kategorilerini.
 *  - Kimse kendi açtığı talebi ekip üyesi olarak yanıtlayamaz ve kendi talebi için
 *    kendine bildirim almaz (adminler de talep açabilir).
 *  - Talebi ilk yanıtlayan ekip üyesi "sorumlu" olur; kullanıcının sonraki
 *    mesajları yalnızca ona bildirilir. Sorumlu artık yetkili değilse tüm yetkililere.
 *  - Giriş yapamayan (banlı / IP'si yasaklı) kullanıcı giriş sayfasından e-posta + şifreyle
 *    talep açabilir. Böyle bir kullanıcı yanıtı sitede göremeyeceği için yanıt e-postayla da gider.
 */
@Service
public class SupportService {

    private static final Logger log = LoggerFactory.getLogger(SupportService.class);

    static final String ROLE_ADMIN = "ADMIN";
    static final String ROLE_SUPERADMIN = "SUPERADMIN";

    private final UserRepository userRepository;
    private final SupportTicketRepository ticketRepository;
    private final SupportTicketMessageRepository messageRepository;
    private final StaffRoleService staffRoleService;
    private final NotificationService notificationService;
    private final PasswordEncoder passwordEncoder;
    private final UserSanctionRepository sanctionRepository;
    private final EmailService emailService;
    private final LoginThrottleService loginThrottleService;
    private final AuditService auditService;

    public SupportService(UserRepository userRepository,
                          SupportTicketRepository ticketRepository,
                          SupportTicketMessageRepository messageRepository,
                          StaffRoleService staffRoleService,
                          NotificationService notificationService,
                          PasswordEncoder passwordEncoder,
                          UserSanctionRepository sanctionRepository,
                          EmailService emailService,
                          LoginThrottleService loginThrottleService,
                          AuditService auditService) {
        this.userRepository = userRepository;
        this.ticketRepository = ticketRepository;
        this.messageRepository = messageRepository;
        this.staffRoleService = staffRoleService;
        this.notificationService = notificationService;
        this.passwordEncoder = passwordEncoder;
        this.sanctionRepository = sanctionRepository;
        this.emailService = emailService;
        this.loginThrottleService = loginThrottleService;
        this.auditService = auditService;
    }

    public List<CategoryDto> categories() {
        return Arrays.stream(SupportCategory.values())
                .map(c -> new CategoryDto(c.name(), c.getLabel(), c.getDescription()))
                .toList();
    }

    // ------------------------------------------------------------ kullanıcı tarafı

    @Transactional
    public TicketDetailDto createTicket(Long userId, SupportCategory category, String subject, String message) {
        User user = requireUser(userId);
        if (category == null) throw new IllegalArgumentException("Lütfen bir destek türü seçin.");

        SupportTicket ticket = new SupportTicket();
        ticket.setUserId(userId);
        ticket.setCategory(category);
        ticket.setSubject(subject.trim());
        ticket.setStatus(SupportStatus.OPEN);
        ticket = ticketRepository.save(ticket);

        addMessage(ticket, userId, false, message);

        for (Long staffId : handlerIds(category, userId)) {
            notificationService.create(staffId, "SUPPORT",
                    "Yeni destek talebi: " + category.getLabel(),
                    user.getDisplayName() + ": " + ticket.getSubject(),
                    ticket.getId(), "/admin/support/" + ticket.getId());
        }
        return detail(ticket, userId, false);
    }

    /**
     * Giriş sayfasından talep: hesabına giremeyen (banlı, IP'si yasaklı) kullanıcı da
     * e-posta + şifresiyle kimliğini kanıtlayıp talep açabilir. Aynı kategoride açık bir
     * talebi varsa yenisi açılmaz (itiraz yağmuru olmasın). Şifre denemeleri girişle ortak sınıra tabidir.
     */
    @Transactional
    public TicketDetailDto createTicketWithCredentials(String email, String password, SupportCategory category,
                                                       String subject, String message, String ip) {
        loginThrottleService.registerAttempt(email, ip);
        User user = userRepository.findByEmail(email == null ? "" : email.trim())
                .filter(u -> password != null && passwordEncoder.matches(password, u.getPassword()))
                .orElseThrow(() -> new IllegalArgumentException("E-posta adresi veya şifre hatalı."));
        loginThrottleService.registerSuccess(email, ip);
        if (category == null) throw new IllegalArgumentException("Lütfen bir destek türü seçin.");
        if (ticketRepository.existsByUserIdAndCategoryAndStatusNot(user.getId(), category, SupportStatus.CLOSED)) {
            throw new IllegalArgumentException("Bu konuda zaten açık bir talebiniz var. Yanıt e-posta adresinize gönderilecek.");
        }
        return createTicket(user.getId(), category, subject, message);
    }

    public List<TicketDto> myTickets(Long userId) {
        List<SupportTicket> tickets = ticketRepository.findByUserIdOrderByLastMessageAtDesc(userId);
        return toDtos(tickets);
    }

    public long myUnreadCount(Long userId) {
        return ticketRepository.countByUserIdAndUserUnreadTrue(userId);
    }

    @Transactional
    public TicketDetailDto myTicket(Long userId, Long ticketId) {
        SupportTicket ticket = requireOwnTicket(userId, ticketId);
        if (ticket.isUserUnread()) {
            ticket.setUserUnread(false);
            ticketRepository.save(ticket);
        }
        return detail(ticket, userId, false);
    }

    @Transactional
    public TicketDetailDto userReply(Long userId, Long ticketId, String content) {
        SupportTicket ticket = requireOwnTicket(userId, ticketId);
        requireNotClosed(ticket);
        User user = requireUser(userId);

        addMessage(ticket, userId, false, content);
        ticket.setStatus(SupportStatus.OPEN);
        ticketRepository.save(ticket);

        List<Long> targets = ticket.getAssignedStaffId() != null && canHandle(ticket.getAssignedStaffId(), ticket)
                ? List.of(ticket.getAssignedStaffId())
                : handlerIds(ticket.getCategory(), userId);
        for (Long staffId : targets) {
            notificationService.create(staffId, "SUPPORT",
                    "Destek talebine yeni mesaj",
                    user.getDisplayName() + ": " + ticket.getSubject(),
                    ticket.getId(), "/admin/support/" + ticket.getId());
        }
        return detail(ticket, userId, false);
    }

    @Transactional
    public TicketDetailDto userClose(Long userId, Long ticketId) {
        SupportTicket ticket = requireOwnTicket(userId, ticketId);
        close(ticket);
        return detail(ticket, userId, false);
    }

    // ------------------------------------------------------------ ekip tarafı

    public Page<TicketDto> staffTickets(Long staffId, SupportStatus status, SupportCategory category, int page, int size) {
        Set<SupportCategory> visible = visibleCategories(staffId);
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        if (visible.isEmpty()) return Page.empty(pageable);
        Page<SupportTicket> tickets = ticketRepository.findForStaff(visible, staffId, status, category, pageable);
        Map<Long, User> users = loadUsers(tickets.getContent());
        return tickets.map(t -> toDto(t, users));
    }

    public long staffOpenCount(Long staffId) {
        Set<SupportCategory> visible = visibleCategories(staffId);
        return visible.isEmpty() ? 0 : ticketRepository.countOpenForStaff(visible, staffId);
    }

    public TicketDetailDto staffTicket(Long staffId, Long ticketId) {
        return detail(requireHandledTicket(staffId, ticketId), staffId, true);
    }

    @Transactional
    public TicketDetailDto staffReply(Long staffId, Long ticketId, String content) {
        SupportTicket ticket = requireHandledTicket(staffId, ticketId);
        requireNotClosed(ticket);

        addMessage(ticket, staffId, true, content);
        ticket.setStatus(SupportStatus.ANSWERED);
        ticket.setUserUnread(true);
        if (ticket.getAssignedStaffId() == null) ticket.setAssignedStaffId(staffId);
        ticketRepository.save(ticket);

        notificationService.create(ticket.getUserId(), "SUPPORT_REPLY",
                "Destek talebiniz yanıtlandı",
                ticket.getSubject(),
                ticket.getId(), "/support/" + ticket.getId());
        emailReplyIfLockedOut(ticket, content);
        auditService.record(AuditAction.SUPPORT_REPLY, auditTarget(ticket),
                AuditService.detail("Tür", ticket.getCategory().getLabel()), AuditService.detail("Yanıt", content));
        return detail(ticket, staffId, true);
    }

    @Transactional
    public TicketDetailDto staffClose(Long staffId, Long ticketId) {
        SupportTicket ticket = requireHandledTicket(staffId, ticketId);
        boolean wasOpen = ticket.getStatus() != SupportStatus.CLOSED;
        close(ticket);
        if (wasOpen) {
            ticket.setUserUnread(true);
            ticketRepository.save(ticket);
            notificationService.create(ticket.getUserId(), "SUPPORT_REPLY",
                    "Destek talebiniz kapatıldı",
                    ticket.getSubject() + " — sorununuz devam ediyorsa yeni bir talep oluşturabilirsiniz.",
                    ticket.getId(), "/support/" + ticket.getId());
            auditService.record(AuditAction.SUPPORT_CLOSE, auditTarget(ticket),
                    AuditService.detail("Tür", ticket.getCategory().getLabel()));
        }
        return detail(ticket, staffId, true);
    }

    private static AuditTarget auditTarget(SupportTicket ticket) {
        return AuditTarget.of("TICKET", ticket.getId(), "#" + ticket.getId() + " " + ticket.getSubject()).about(ticket.getUserId());
    }

    /**
     * Banlı kullanıcı bildirimi sitede göremez: ban itirazına ya da banlı birinin talebine
     * verilen yanıt e-postayla da gider. E-posta gitmese de yanıt kaydedilmiştir.
     */
    private void emailReplyIfLockedOut(SupportTicket ticket, String content) {
        boolean lockedOut = ticket.getCategory() == SupportCategory.BAN_APPEAL
                || sanctionRepository.isBanned(ticket.getUserId(), LocalDateTime.now());
        if (!lockedOut) return;
        userRepository.findById(ticket.getUserId()).ifPresent(u -> {
            try {
                emailService.sendSupportReplyEmail(u.getEmail(), u.getDisplayName(), ticket.getId(),
                        ticket.getSubject(), content.trim());
            } catch (RuntimeException e) {
                log.warn("Destek yanıtı e-postası gönderilemedi. ticketId={}", ticket.getId(), e);
            }
        });
    }

    /** Oturumdaki ekip üyesinin sorumlu olduğu kategoriler. */
    public List<String> myStaffCategories(Long staffId) {
        return visibleCategories(staffId).stream().map(Enum::name).sorted().toList();
    }

    // ------------------------------------------------------------ yardımcılar

    /**
     * Talebi bildirilecek ekip üyeleri: kategoriye bakan unvanı taşıyan admin / site yöneticileri.
     * Kimse yoksa site yöneticileri, o da yoksa tüm adminler. Talep sahibi hiçbir zaman dahil değildir.
     */
    List<Long> handlerIds(SupportCategory category, Long excludeUserId) {
        Set<Long> superAdmins = new LinkedHashSet<>(userRepository.findIdsByRoleIn(List.of(ROLE_SUPERADMIN)));
        Set<Long> admins = new LinkedHashSet<>(userRepository.findIdsByRoleIn(List.of(ROLE_ADMIN)));

        Set<Long> ids = new LinkedHashSet<>();
        for (Long id : staffRoleService.userIdsCovering(category)) {
            // Rolü USER'a düşürülmüş eski ekip üyesinin unvanı sayılmaz.
            if (superAdmins.contains(id) || admins.contains(id)) ids.add(id);
        }
        ids.remove(excludeUserId);
        if (ids.isEmpty()) {
            ids.addAll(superAdmins);
            ids.remove(excludeUserId);
        }
        if (ids.isEmpty()) {
            ids.addAll(admins);
            ids.remove(excludeUserId);
        }
        return new ArrayList<>(ids);
    }

    private Set<SupportCategory> visibleCategories(Long staffId) {
        User staff = requireUser(staffId);
        if (!ROLE_SUPERADMIN.equals(staff.getRole()) && !ROLE_ADMIN.equals(staff.getRole())) {
            throw new ForbiddenException("Bu işlem için yetkiniz yok.");
        }
        return visibleCategoriesOf(staff);
    }

    private boolean canHandle(Long staffId, SupportTicket ticket) {
        if (staffId.equals(ticket.getUserId())) return false;
        return userRepository.findById(staffId)
                .map(u -> visibleCategoriesOf(u).contains(ticket.getCategory()))
                .orElse(false);
    }

    private Set<SupportCategory> visibleCategoriesOf(User u) {
        if (ROLE_SUPERADMIN.equals(u.getRole())) return EnumSet.allOf(SupportCategory.class);
        if (!ROLE_ADMIN.equals(u.getRole())) return Set.of();
        return staffRoleService.categoriesOf(u);
    }

    private SupportTicket requireHandledTicket(Long staffId, Long ticketId) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new NotFoundException("Destek talebi bulunamadı."));
        if (staffId.equals(ticket.getUserId())) {
            throw new ForbiddenException("Kendi açtığınız destek talebini ekip olarak yanıtlayamazsınız.");
        }
        if (!visibleCategories(staffId).contains(ticket.getCategory())) {
            throw new ForbiddenException("Bu destek kategorisine bakan bir ekip unvanınız yok.");
        }
        return ticket;
    }

    private SupportTicket requireOwnTicket(Long userId, Long ticketId) {
        return ticketRepository.findById(ticketId)
                .filter(t -> t.getUserId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Destek talebi bulunamadı."));
    }

    private void requireNotClosed(SupportTicket ticket) {
        if (ticket.getStatus() == SupportStatus.CLOSED) {
            throw new IllegalArgumentException("Bu talep kapatıldı. Sorununuz devam ediyorsa yeni bir talep oluşturun.");
        }
    }

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));
    }

    private void close(SupportTicket ticket) {
        if (ticket.getStatus() == SupportStatus.CLOSED) return;
        ticket.setStatus(SupportStatus.CLOSED);
        ticket.setClosedAt(LocalDateTime.now());
        ticketRepository.save(ticket);
    }

    private void addMessage(SupportTicket ticket, Long senderId, boolean fromStaff, String content) {
        SupportTicketMessage m = new SupportTicketMessage();
        m.setTicketId(ticket.getId());
        m.setSenderId(senderId);
        m.setFromStaff(fromStaff);
        m.setContent(content.trim());
        m = messageRepository.save(m);
        ticket.setLastMessageAt(m.getCreatedAt() != null ? m.getCreatedAt() : LocalDateTime.now());
    }

    private TicketDetailDto detail(SupportTicket ticket, Long viewerId, boolean staffView) {
        List<SupportTicketMessage> messages = messageRepository.findByTicketIdOrderByCreatedAtAsc(ticket.getId());
        Set<Long> ids = messages.stream().map(SupportTicketMessage::getSenderId).collect(Collectors.toSet());
        ids.add(ticket.getUserId());
        if (ticket.getAssignedStaffId() != null) ids.add(ticket.getAssignedStaffId());
        Map<Long, User> users = userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        Map<Long, String> teamLabels = new HashMap<>();
        List<MessageDto> msgDtos = messages.stream().map(m -> {
            User s = users.get(m.getSenderId());
            String name = s != null ? s.getDisplayName() : "Silinmiş kullanıcı";
            if (m.isFromStaff()) {
                // Discord'daki gibi: "Ayşe (Moderasyon Ekibi)". Unvanı yoksa "Destek Ekibi".
                String team = teamLabels.computeIfAbsent(m.getSenderId(),
                        id -> staffRoleService.teamLabel(id, ticket.getCategory()).orElse("Destek Ekibi"));
                name = name + " (" + team + ")";
            }
            return new MessageDto(m.getId(), m.getSenderId(), name, s != null ? s.getAvatarUrl() : null,
                    m.isFromStaff(), m.getSenderId().equals(viewerId), m.getContent(), m.getCreatedAt());
        }).toList();

        boolean canReply = ticket.getStatus() != SupportStatus.CLOSED;
        return new TicketDetailDto(toDto(ticket, users), msgDtos, canReply);
    }

    private List<TicketDto> toDtos(List<SupportTicket> tickets) {
        Map<Long, User> users = loadUsers(tickets);
        return tickets.stream().map(t -> toDto(t, users)).toList();
    }

    private Map<Long, User> loadUsers(List<SupportTicket> tickets) {
        Set<Long> ids = new HashSet<>();
        for (SupportTicket t : tickets) {
            ids.add(t.getUserId());
            if (t.getAssignedStaffId() != null) ids.add(t.getAssignedStaffId());
        }
        return userRepository.findAllById(ids).stream().collect(Collectors.toMap(User::getId, u -> u));
    }

    private TicketDto toDto(SupportTicket t, Map<Long, User> users) {
        User owner = users.get(t.getUserId());
        User staff = t.getAssignedStaffId() != null ? users.get(t.getAssignedStaffId()) : null;
        return new TicketDto(
                t.getId(),
                t.getCategory().name(), t.getCategory().getLabel(),
                t.getSubject(),
                t.getStatus().name(), t.getStatus().getLabel(),
                t.getUserId(),
                owner != null ? owner.getDisplayName() : "Silinmiş kullanıcı",
                owner != null ? owner.getEmail() : null,
                t.getAssignedStaffId(),
                staff != null ? staff.getDisplayName() : null,
                t.isUserUnread(),
                t.getCreatedAt(), t.getLastMessageAt(), t.getClosedAt());
    }
}
