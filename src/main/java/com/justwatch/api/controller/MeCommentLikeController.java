package com.justwatch.api.controller;

import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.CommentLikeService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me/comment-likes")
public class MeCommentLikeController {

    private final CommentLikeService commentLikeService;
    private final CurrentUserService currentUserService;

    public MeCommentLikeController(CommentLikeService commentLikeService, CurrentUserService currentUserService) {
        this.commentLikeService = commentLikeService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/{commentId}")
    public ResponseEntity<Void> like(@PathVariable Long commentId) {
        Long userId = currentUserService.getCurrentUserId();
        commentLikeService.like(userId, commentId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> unlike(@PathVariable Long commentId) {
        Long userId = currentUserService.getCurrentUserId();
        commentLikeService.unlike(userId, commentId);
        return ResponseEntity.noContent().build();
    }
}
