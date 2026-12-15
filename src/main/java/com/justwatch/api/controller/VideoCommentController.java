package com.justwatch.api.controller;

import com.justwatch.api.dto.VideoCommentResponseDto;
import com.justwatch.api.model.User;
import com.justwatch.api.model.VideoComment;
import com.justwatch.api.repository.CommentLikeRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.VideoCommentRepository;
import com.justwatch.api.service.VideoCommentService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/videos")
public class VideoCommentController {

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final VideoCommentService videoCommentService;
    private final VideoCommentRepository videoCommentRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final UserRepository userRepository;

    public VideoCommentController(VideoCommentService videoCommentService,
                                   VideoCommentRepository videoCommentRepository,
                                   CommentLikeRepository commentLikeRepository,
                                   UserRepository userRepository) {
        this.videoCommentService = videoCommentService;
        this.videoCommentRepository = videoCommentRepository;
        this.commentLikeRepository = commentLikeRepository;
        this.userRepository = userRepository;
    }

    /**
     * Sayfa kaç yorum içerirse içersin sorgu sayısı sabittir:
     * yorumlar + kullanıcılar + beğeni sayıları + yanıt sayıları + beğendiklerim.
     */
    @GetMapping("/{videoId}/comments")
    public ResponseEntity<Page<VideoCommentResponseDto>> listComments(
            @PathVariable Long videoId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        int safeSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<VideoComment> commentsPage = videoCommentService.getRootCommentsByVideo(videoId, Math.max(page, 0), safeSize);

        List<VideoComment> comments = commentsPage.getContent();
        List<Long> commentIds = comments.stream().map(VideoComment::getId).toList();

        Map<Long, User> userMap = resolveUsers(comments);
        Set<Long> likedIds = resolveLikedIds(commentIds);
        Map<Long, Long> likeCounts = countLikes(commentIds);
        Map<Long, Long> replyCounts = countReplies(commentIds);

        Page<VideoCommentResponseDto> dtoPage =
                commentsPage.map(c -> toDto(c, userMap, likedIds, likeCounts, replyCounts));
        return ResponseEntity.ok(dtoPage);
    }

    @GetMapping("/{videoId}/comments/{commentId}/replies")
    public ResponseEntity<List<VideoCommentResponseDto>> listReplies(
            @PathVariable Long videoId,
            @PathVariable Long commentId) {

        List<VideoComment> replies = videoCommentService.getReplies(commentId);
        List<Long> replyIds = replies.stream().map(VideoComment::getId).toList();

        Map<Long, User> userMap = resolveUsers(replies);
        Set<Long> likedIds = resolveLikedIds(replyIds);
        Map<Long, Long> likeCounts = countLikes(replyIds);

        // Yanıtın yanıtı olamaz, o yüzden yanıt sayısı sorgusuna gerek yok.
        List<VideoCommentResponseDto> dtos = replies.stream()
                .map(c -> toDto(c, userMap, likedIds, likeCounts, Map.of()))
                .toList();
        return ResponseEntity.ok(dtos);
    }

    /** Tüm sayımlar önceden hazırlanan map lerden okunur; bu metotta sorgu yapılmaz. */
    private VideoCommentResponseDto toDto(VideoComment c,
                                          Map<Long, User> userMap,
                                          Set<Long> likedIds,
                                          Map<Long, Long> likeCounts,
                                          Map<Long, Long> replyCounts) {
        User u = userMap.get(c.getUserId());
        String displayName = null, avatarUrl = null;
        if (u != null) {
            displayName = u.getDisplayName() != null && !u.getDisplayName().isBlank() ? u.getDisplayName() : u.getEmail();
            avatarUrl = u.getAvatarUrl();
        }

        long likeCount = likeCounts.getOrDefault(c.getId(), 0L);
        long replyCount = replyCounts.getOrDefault(c.getId(), 0L);
        boolean likedByMe = likedIds.contains(c.getId());

        return new VideoCommentResponseDto(c.getId(), c.getUserId(), displayName, avatarUrl,
                c.getComment(), c.getParentId(), c.getIsEdited(),
                c.getUpdatedAt(), c.getCreatedAt(), likeCount, replyCount, likedByMe).withSpoiler(c.isSpoiler());
    }

    private Set<Long> resolveLikedIds(List<Long> commentIds) {
        if (commentIds.isEmpty()) {
            return Set.of();
        }
        Long currentUserId = resolveCurrentUserId();
        if (currentUserId == null) {
            return Set.of();
        }
        return commentLikeRepository.findLikedCommentIdsByUserIdAndCommentIdIn(currentUserId, commentIds);
    }

    /** Sayfadaki tüm yorumların beğeni sayısı: tek GROUP BY sorgusu. */
    private Map<Long, Long> countLikes(List<Long> commentIds) {
        if (commentIds.isEmpty()) {
            return Map.of();
        }
        return toCountMap(commentLikeRepository.countByCommentIdIn(commentIds));
    }

    /**
     * Sayfadaki tüm yorumların yanıt sayısı: tek GROUP BY sorgusu.
     * Önceden yanıtların tüm satırları sadece saymak için çekiliyordu.
     */
    private Map<Long, Long> countReplies(List<Long> commentIds) {
        if (commentIds.isEmpty()) {
            return Map.of();
        }
        return toCountMap(videoCommentRepository.countRepliesByParentIdIn(commentIds));
    }

    private static Map<Long, Long> toCountMap(List<Object[]> rows) {
        Map<Long, Long> out = new HashMap<>();
        for (Object[] row : rows) {
            if (row != null && row.length == 2 && row[0] != null && row[1] != null) {
                out.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
            }
        }
        return out;
    }

    private Long resolveCurrentUserId() {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) return null;
            String email = (String) auth.getPrincipal();
            return userRepository.findByEmail(email).map(User::getId).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    private Map<Long, User> resolveUsers(List<VideoComment> comments) {
        Set<Long> userIds = new LinkedHashSet<>();
        for (VideoComment c : comments) {
            if (c != null && c.getUserId() != null) userIds.add(c.getUserId());
        }
        Map<Long, User> out = new HashMap<>();
        if (userIds.isEmpty()) return out;
        for (User u : userRepository.findAllById(userIds)) {
            if (u != null && u.getId() != null) out.put(u.getId(), u);
        }
        return out;
    }
}
