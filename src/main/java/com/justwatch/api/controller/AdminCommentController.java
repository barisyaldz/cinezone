package com.justwatch.api.controller;

import com.justwatch.api.dto.AdminCommentDto;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.AdminCommentService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/comments")
public class AdminCommentController {

    private final AdminCommentService adminCommentService;
    private final CurrentUserService currentUserService;

    public AdminCommentController(AdminCommentService adminCommentService, CurrentUserService currentUserService) {
        this.adminCommentService = adminCommentService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public ResponseEntity<Page<AdminCommentDto>> listComments(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestParam(name = "query", required = false) String query
    ) {
        return ResponseEntity.ok(adminCommentService.listComments(page, size, query));
    }

    @PatchMapping("/{commentId}/spoiler")
    public ResponseEntity<java.util.Map<String, Boolean>> setSpoiler(@PathVariable Long commentId,
                                                                     @RequestBody SpoilerRequest request) {
        boolean spoiler = adminCommentService.setSpoiler(currentUserService.getCurrentUserId(), commentId,
                Boolean.TRUE.equals(request.getSpoiler()));
        return ResponseEntity.ok(java.util.Map.of("spoiler", spoiler));
    }

    public static class SpoilerRequest {
        private Boolean spoiler;
        public Boolean getSpoiler() { return spoiler; }
        public void setSpoiler(Boolean spoiler) { this.spoiler = spoiler; }
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(@PathVariable Long commentId) {
        adminCommentService.deleteComment(commentId);
        return ResponseEntity.noContent().build();
    }
}
