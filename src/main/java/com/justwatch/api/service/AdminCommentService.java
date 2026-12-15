package com.justwatch.api.service;

import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;
import static com.justwatch.api.service.AuditService.detail;

import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.dto.AdminCommentDto;
import com.justwatch.api.model.User;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.VideoComment;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.VideoCommentRepository;
import com.justwatch.api.repository.VideoRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class AdminCommentService {

    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final VideoCommentRepository videoCommentRepository;
    private final UserRepository userRepository;
    private final VideoRepository videoRepository;
    private final NotificationService notificationService;
    private final CommentRemovalService commentRemovalService;
    private final AuditService auditService;

    public AdminCommentService(VideoCommentRepository videoCommentRepository,
                               UserRepository userRepository,
                               VideoRepository videoRepository,
                               NotificationService notificationService,
                               CommentRemovalService commentRemovalService,
                               AuditService auditService) {
        this.videoCommentRepository = videoCommentRepository;
        this.userRepository = userRepository;
        this.videoRepository = videoRepository;
        this.notificationService = notificationService;
        this.commentRemovalService = commentRemovalService;
        this.auditService = auditService;
    }

    public Page<AdminCommentDto> listComments(int page, int size, String query) {
        int safePage = Math.max(page, DEFAULT_PAGE);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);

        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<VideoComment> commentPage = (query != null && !query.isBlank())
                ? videoCommentRepository.searchComments(query.trim(), pageable)
                : videoCommentRepository.findAll(pageable);

        List<VideoComment> content = commentPage.getContent();

        Map<Long, User> userById = loadUsers(content);
        Map<Long, Video> videoById = loadVideos(content);

        return commentPage.map(c -> {
            AdminCommentDto dto = new AdminCommentDto();
            dto.setId(c.getId());
            dto.setVideoId(c.getVideoId());
            dto.setUserId(c.getUserId());
            dto.setComment(c.getComment());
            dto.setCreatedAt(c.getCreatedAt());
            dto.setSpoiler(c.isSpoiler());

            Video v = videoById.get(c.getVideoId());
            if (v != null) {
                dto.setVideoTitle(v.getTitle());
            }

            User u = userById.get(c.getUserId());
            if (u != null) {
                dto.setUserEmail(u.getEmail());
                dto.setUserDisplayName(u.getDisplayName());
            }

            return dto;
        });
    }

    /**
     * Yorumu spoiler olarak işaretler ya da işareti kaldırır. İşaretlenince yorum sahibine
     * bildirim gider (kendi yorumunu işaretleyen admine gitmez); kaldırılınca bildirim yok.
     */
    @Transactional
    public boolean setSpoiler(Long adminId, Long commentId, boolean spoiler) {
        VideoComment c = videoCommentRepository.findById(commentId)
                .orElseThrow(() -> new NotFoundException("Yorum bulunamadı."));
        if (c.isSpoiler() == spoiler) return spoiler;
        c.setSpoiler(spoiler);
        c.setSpoilerMarkedBy(spoiler ? adminId : null);
        videoCommentRepository.save(c);
        auditService.record(spoiler ? AuditAction.COMMENT_SPOILER_ON : AuditAction.COMMENT_SPOILER_OFF, target(c),
                detail("Yazan", authorOf(c)), detail("Yorum", c.getComment()));

        if (spoiler && !c.getUserId().equals(adminId)) {
            String title = videoRepository.findById(c.getVideoId()).map(Video::getTitle).orElse("bir film");
            String preview = c.getComment().length() > 60 ? c.getComment().substring(0, 60) + "…" : c.getComment();
            notificationService.create(c.getUserId(), "COMMENT_SPOILER",
                    "Yorumun spoiler içeriyor",
                    "\"" + title + "\" filmine yazdığın \"" + preview + "\" yorumu bir yönetici tarafından spoiler "
                            + "olarak işaretlendi ve diğer kullanıcılara bulanık gösteriliyor. Lütfen yorumlarında "
                            + "filmin önemli olaylarını açık etmemeye dikkat et.",
                    c.getId(), "/movies/" + c.getVideoId());
        }
        return spoiler;
    }

    @Transactional
    public void deleteComment(Long commentId) {
        VideoComment c = videoCommentRepository.findById(commentId)
                .orElseThrow(() -> new NotFoundException("Yorum bulunamadı."));
        // Silinen metin başka yerde kalmaz: itiraz gelirse bakılabilsin diye kayda yazılır.
        auditService.record(AuditAction.COMMENT_DELETE, target(c), detail("Yazan", authorOf(c)),
                detail("Tür", c.getParentId() == null ? "Yorum" : "Yanıt"), detail("Yorum", c.getComment()),
                detail("Yazılma", c.getCreatedAt()));
        commentRemovalService.remove(List.of(commentId));
    }

    private AuditTarget target(VideoComment c) {
        String title = videoRepository.findById(c.getVideoId()).map(Video::getTitle).orElse("Silinmiş film");
        return AuditTarget.of("COMMENT", c.getId(), title + " filmindeki yorum").about(c.getUserId());
    }

    private String authorOf(VideoComment c) {
        return userRepository.findById(c.getUserId())
                .map(u -> u.getDisplayName() + " (" + u.getEmail() + ")").orElse("Silinmiş kullanıcı");
    }

    private Map<Long, User> loadUsers(List<VideoComment> comments) {
        Set<Long> ids = new LinkedHashSet<>();
        for (VideoComment c : comments) {
            if (c.getUserId() != null) ids.add(c.getUserId());
        }
        Map<Long, User> map = new HashMap<>();
        if (ids.isEmpty()) return map;
        for (User u : userRepository.findAllById(ids)) {
            if (u != null) map.put(u.getId(), u);
        }
        return map;
    }

    private Map<Long, Video> loadVideos(List<VideoComment> comments) {
        Set<Long> ids = new LinkedHashSet<>();
        for (VideoComment c : comments) {
            if (c.getVideoId() != null) ids.add(c.getVideoId());
        }
        Map<Long, Video> map = new HashMap<>();
        if (ids.isEmpty()) return map;
        for (Video v : videoRepository.findAllById(ids)) {
            if (v != null) map.put(v.getId(), v);
        }
        return map;
    }
}
