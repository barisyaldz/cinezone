package com.justwatch.api.controller;

import com.justwatch.api.dto.MyCommentDto;
import org.springframework.data.domain.Page;
import com.justwatch.api.dto.VideoCommentResponseDto;
import com.justwatch.api.model.VideoComment;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.CommentLikeRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.VideoCommentRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.VideoCommentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/me")
public class MeVideoCommentController {

    private final VideoCommentService videoCommentService;
    private final VideoCommentRepository videoCommentRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;

    public MeVideoCommentController(VideoCommentService videoCommentService,
                                     VideoCommentRepository videoCommentRepository,
                                     CommentLikeRepository commentLikeRepository,
                                     CurrentUserService currentUserService,
                                     UserRepository userRepository) {
        this.videoCommentService = videoCommentService;
        this.videoCommentRepository = videoCommentRepository;
        this.commentLikeRepository = commentLikeRepository;
        this.currentUserService = currentUserService;
        this.userRepository = userRepository;
    }

    @PostMapping("/comments/{videoId}")
    public ResponseEntity<VideoCommentResponseDto> addComment(
            @PathVariable Long videoId,
            @Valid @RequestBody CommentRequest request
    ) {
        Long userId = currentUserService.getCurrentUserId();
        VideoComment saved = videoCommentService.addComment(userId, videoId, request.getComment());
        return ResponseEntity.ok(toDto(saved));
    }

    @PostMapping("/replies/{commentId}")
    public ResponseEntity<VideoCommentResponseDto> addReply(
            @PathVariable Long commentId,
            @Valid @RequestBody CommentRequest request
    ) {
        Long userId = currentUserService.getCurrentUserId();
        VideoComment saved = videoCommentService.addReply(userId, commentId, request.getComment());
        return ResponseEntity.ok(toDto(saved));
    }

    @PatchMapping("/comments/{commentId}")
    public ResponseEntity<VideoCommentResponseDto> editComment(
            @PathVariable Long commentId,
            @Valid @RequestBody CommentRequest request
    ) {
        Long userId = currentUserService.getCurrentUserId();
        VideoComment updated = videoCommentService.editComment(userId, commentId, request.getComment());
        return ResponseEntity.ok(toDto(updated));
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Void> deleteMyComment(@PathVariable Long commentId) {
        Long userId = currentUserService.getCurrentUserId();
        videoCommentService.deleteMyComment(userId, commentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/comments")
    public ResponseEntity<Page<MyCommentDto>> getMyComments(@RequestParam(defaultValue = "0") int page,
                                                            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(videoCommentService.getMyComments(currentUserService.getCurrentUserId(), page, size));
    }

    /** Tek yorumluk yanıtlar için. */
    private VideoCommentResponseDto toDto(VideoComment c) {
        long likeCount = commentLikeRepository.countByCommentId(c.getId());
        long replyCount = c.getParentId() == null ? videoCommentRepository.countByParentId(c.getId()) : 0;
        return build(c, userRepository.findById(c.getUserId()).orElse(null), likeCount, replyCount);
    }

    private VideoCommentResponseDto build(VideoComment c, User author, long likeCount, long replyCount) {
        String displayName = null, avatarUrl = null;
        if (author != null) {
            displayName = author.getDisplayName() != null && !author.getDisplayName().isBlank()
                    ? author.getDisplayName() : author.getEmail();
            avatarUrl = author.getAvatarUrl();
        }

        return new VideoCommentResponseDto(
                c.getId(), c.getUserId(), displayName, avatarUrl,
                c.getComment(), c.getParentId(), c.getIsEdited(),
                c.getUpdatedAt(), c.getCreatedAt(), likeCount, replyCount, false
        ).withSpoiler(c.isSpoiler());
    }

    public static class CommentRequest {
        @NotBlank(message = "Yorum boş olamaz.")
        @Size(min = 2, max = 1000, message = "Yorum 2-1000 karakter arasında olmalıdır.")
        private String comment;

        public String getComment() { return comment; }
        public void setComment(String comment) { this.comment = comment; }
    }
}
