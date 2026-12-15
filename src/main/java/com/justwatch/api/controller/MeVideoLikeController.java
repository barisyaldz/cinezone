package com.justwatch.api.controller;

import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.VideoLikeService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/me/likes")
public class MeVideoLikeController {

    private final VideoLikeService videoLikeService;
    private final CurrentUserService currentUserService;

    public MeVideoLikeController(VideoLikeService videoLikeService, CurrentUserService currentUserService) {
        this.videoLikeService = videoLikeService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/{videoId}")
    public ResponseEntity<Void> like(@PathVariable Long videoId) {
        Long userId = currentUserService.getCurrentUserId();
        videoLikeService.like(userId, videoId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{videoId}")
    public ResponseEntity<Void> unlike(@PathVariable Long videoId) {
        Long userId = currentUserService.getCurrentUserId();
        videoLikeService.unlike(userId, videoId);
        return ResponseEntity.noContent().build();
    }
}
