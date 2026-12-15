package com.justwatch.api.service;

import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;
import static com.justwatch.api.service.AuditService.change;
import static com.justwatch.api.service.AuditService.detail;

import com.justwatch.api.exception.ForbiddenException;
import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.dto.AdminUserCommentDto;
import com.justwatch.api.dto.AdminUserDto;
import com.justwatch.api.dto.AdminUserWatchHistoryDto;
import com.justwatch.api.model.User;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.WatchHistory;
import com.justwatch.api.repository.VideoCommentRepository.CommentAdminView;
import com.justwatch.api.repository.*;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AdminUserService {

    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final UserRepository userRepository;
    private final VideoCommentRepository videoCommentRepository;
    private final WatchHistoryRepository watchHistoryRepository;
    private final VideoRepository videoRepository;
    private final UserSanctionRepository sanctionRepository;
    private final AccountDeletionService accountDeletionService;
    private final AuditService auditService;

    public AdminUserService(UserRepository userRepository,
                            VideoCommentRepository videoCommentRepository,
                            WatchHistoryRepository watchHistoryRepository,
                            VideoRepository videoRepository,
                            UserSanctionRepository sanctionRepository,
                            AccountDeletionService accountDeletionService,
                            AuditService auditService) {
        this.userRepository = userRepository;
        this.videoCommentRepository = videoCommentRepository;
        this.watchHistoryRepository = watchHistoryRepository;
        this.videoRepository = videoRepository;
        this.sanctionRepository = sanctionRepository;
        this.accountDeletionService = accountDeletionService;
        this.auditService = auditService;
    }

    public Page<AdminUserDto> listUsers(String query, int page, int size) {
        int safePage = Math.max(page, DEFAULT_PAGE);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<User> users = (query != null && !query.isBlank())
                ? userRepository.searchByEmailOrDisplayName(query.trim(), pageable)
                : userRepository.findAll(pageable);

        // "Banlı" rozeti: sayfadaki kullanıcılar için tek sorgu.
        Set<Long> banned = users.isEmpty() ? Set.of() : Set.copyOf(sanctionRepository.findBannedUserIds(
                users.map(User::getId).getContent(), LocalDateTime.now()));
        return users.map(u -> toDto(u, banned.contains(u.getId())));
    }

    public AdminUserDto getUser(Long userId) {
        return toDto(userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı.")));
    }

    @Transactional
    public AdminUserDto updateRole(Long callerId, Long userId, String role) {
        if (!"USER".equals(role) && !"ADMIN".equals(role) && !"SUPERADMIN".equals(role)) {
            throw new RuntimeException("Geçersiz rol");
        }

        User caller = userRepository.findById(callerId)
                .orElseThrow(() -> new NotFoundException("Oturumdaki kullanıcı bulunamadı."));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));

        // Yetki vermek de almak da yalnız site yöneticisinin işi.
        if (!"SUPERADMIN".equals(caller.getRole())) {
            throw new ForbiddenException("Kullanıcı rolünü yalnızca site yöneticisi değiştirebilir.");
        }
        if ("SUPERADMIN".equals(user.getRole())) {
            throw new RuntimeException("Site yöneticisinin rolü değiştirilemez");
        }

        String oldRole = user.getRole();
        user.setRole(role);
        userRepository.save(user);
        auditService.record(AuditAction.USER_ROLE, AuditTarget.user(user), change("Rol", roleLabel(oldRole), roleLabel(role)));
        return toDto(user);
    }

    @Transactional
    public AdminUserDto updateStatus(Long callerId, Long userId, Boolean enabled) {
        if (enabled == null) throw new RuntimeException("Hesap durumu (aktif/pasif) belirtilmelidir.");
        if (callerId.equals(userId)) throw new RuntimeException("Kendi hesabınızı devre dışı bırakamazsınız");

        User caller = userRepository.findById(callerId)
                .orElseThrow(() -> new NotFoundException("Oturumdaki kullanıcı bulunamadı."));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));

        if ("SUPERADMIN".equals(user.getRole())) {
            throw new RuntimeException("Site yöneticisi hesabı devre dışı bırakılamaz");
        }
        if ("ADMIN".equals(user.getRole()) && !"SUPERADMIN".equals(caller.getRole())) {
            throw new RuntimeException("Admin hesabını sadece site yöneticisi devre dışı bırakabilir");
        }

        user.setEnabled(enabled);
        userRepository.save(user);
        auditService.record(enabled ? AuditAction.USER_ENABLE : AuditAction.USER_DISABLE, AuditTarget.user(user));
        return toDto(user);
    }

    @Transactional
    public void deleteUser(Long callerId, Long userId) {
        if (callerId.equals(userId)) {
            throw new RuntimeException("Kendi hesabınızı silemezsiniz");
        }

        User caller = userRepository.findById(callerId)
                .orElseThrow(() -> new NotFoundException("Oturumdaki kullanıcı bulunamadı."));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));

        if ("SUPERADMIN".equals(user.getRole())) {
            throw new RuntimeException("Site yöneticisi hesabı silinemez");
        }
        if ("ADMIN".equals(user.getRole()) && !"SUPERADMIN".equals(caller.getRole())) {
            throw new RuntimeException("Admin hesabını sadece site yöneticisi silebilir");
        }

        auditService.record(AuditAction.USER_DELETE, AuditTarget.user(user),
                detail("Rol", roleLabel(user.getRole())), detail("Kayıt tarihi", user.getCreatedAt()),
                detail("Silinen yorum", videoCommentRepository.findIdsByUserId(userId).size()));
        accountDeletionService.delete(user);
    }

    private static String roleLabel(String role) {
        return switch (role) {
            case "SUPERADMIN" -> "Site Yöneticisi";
            case "ADMIN" -> "Admin";
            default -> "Kullanıcı";
        };
    }

    public Page<AdminUserCommentDto> getUserComments(Long userId, int page, int size) {
        if (!userRepository.existsById(userId)) {
            throw new NotFoundException("Kullanıcı bulunamadı.");
        }
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(size, 50));
        Page<CommentAdminView> comments = videoCommentRepository.findByUserIdForAdmin(userId, pageable);

        Set<Long> videoIds = comments.getContent().stream().map(CommentAdminView::getVideoId).collect(Collectors.toSet());
        Map<Long, Video> videoMap = videoRepository.findAllById(videoIds).stream()
                .collect(Collectors.toMap(Video::getId, v -> v));

        return comments.map(c -> {
            Video video = videoMap.get(c.getVideoId());
            return new AdminUserCommentDto(
                    c.getId(),
                    c.getVideoId(),
                    video != null ? video.getTitle() : "Silinmiş Video",
                    c.getComment(),
                    c.getParentId() != null,
                    c.getCreatedAt()
            );
        });
    }

    public Page<AdminUserWatchHistoryDto> getUserWatchHistory(Long userId, int page, int size) {
        if (!userRepository.existsById(userId)) {
            throw new NotFoundException("Kullanıcı bulunamadı.");
        }
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(size, 50));
        Page<WatchHistory> history = watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(userId, pageable);

        Set<Long> videoIds = history.getContent().stream().map(WatchHistory::getVideoId).collect(Collectors.toSet());
        Map<Long, Video> videoMap = videoRepository.findAllById(videoIds).stream()
                .collect(Collectors.toMap(Video::getId, v -> v));

        return history.map(h -> {
            Video video = videoMap.get(h.getVideoId());
            String posterUrl = (video != null && video.getPosterPath() != null)
                    ? "https://image.tmdb.org/t/p/w92" + video.getPosterPath()
                    : null;
            return new AdminUserWatchHistoryDto(
                    h.getVideoId(),
                    video != null ? video.getTitle() : "Silinmiş Video",
                    posterUrl,
                    h.getWatchedAt()
            );
        });
    }

    private AdminUserDto toDto(User u) {
        return toDto(u, sanctionRepository.isBanned(u.getId(), LocalDateTime.now()));
    }

    private AdminUserDto toDto(User u, boolean banned) {
        AdminUserDto dto = new AdminUserDto(u.getId(), u.getEmail(), u.getDisplayName(),
                u.getRole(), u.getEnabled(), u.getCreatedAt(), u.getUpdatedAt());
        dto.setAvatarUrl(u.getAvatarUrl());
        dto.setBanned(banned);
        return dto;
    }
}
