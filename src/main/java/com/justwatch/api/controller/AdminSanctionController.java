package com.justwatch.api.controller;

import com.justwatch.api.model.SanctionType;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.ModerationService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Kullanıcı yaptırımları (uyarı, yorum/mesaj yasağı, timeout, ban). /api/admin/** zaten ADMIN/SUPERADMIN'e kapalı. */
@RestController
@RequestMapping("/api/admin")
public class AdminSanctionController {

    private final ModerationService moderationService;
    private final CurrentUserService currentUserService;

    public AdminSanctionController(ModerationService moderationService, CurrentUserService currentUserService) {
        this.moderationService = moderationService;
        this.currentUserService = currentUserService;
    }

    /** Yaptırımlar sayfası: filter = bans | active | all, q = kullanıcı adı / e-posta araması. */
    @GetMapping("/sanctions")
    public Page<ModerationService.SanctionListItem> list(@RequestParam(defaultValue = "bans") String filter,
                                                         @RequestParam(defaultValue = "") String q,
                                                         @RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "20") int size) {
        return moderationService.list(currentUserService.getCurrentUserId(), filter, q, page, size);
    }

    @GetMapping("/users/{userId}/sanctions")
    public ResponseEntity<ModerationService.ModerationOverview> overview(@PathVariable Long userId) {
        return ResponseEntity.ok(moderationService.overview(currentUserService.getCurrentUserId(), userId));
    }

    @PostMapping("/users/{userId}/sanctions")
    public ResponseEntity<ModerationService.SanctionDto> apply(@PathVariable Long userId,
                                                               @RequestBody SanctionRequest request) {
        return ResponseEntity.ok(moderationService.apply(currentUserService.getCurrentUserId(), userId,
                request.getType(), request.getReason(), request.getDurationMinutes(), request.getMessage()));
    }

    /** Kaldır + isteğe bağlı kullanıcıya mesaj: { "message": "..." } */
    @PostMapping("/sanctions/{sanctionId}/revoke")
    public ResponseEntity<ModerationService.SanctionDto> revokeWithMessage(@PathVariable Long sanctionId,
                                                                           @RequestBody(required = false) RevokeRequest request) {
        return ResponseEntity.ok(moderationService.revoke(currentUserService.getCurrentUserId(), sanctionId,
                request == null ? null : request.message()));
    }

    public record RevokeRequest(String message) {}

    @DeleteMapping("/sanctions/{sanctionId}")
    public ResponseEntity<ModerationService.SanctionDto> revoke(@PathVariable Long sanctionId) {
        return ResponseEntity.ok(moderationService.revoke(currentUserService.getCurrentUserId(), sanctionId));
    }

    public static class SanctionRequest {
        private SanctionType type;
        private String reason;
        /** null: süresiz. Uyarıda yok sayılır. */
        private Integer durationMinutes;
        /** Yöneticinin kullanıcıya mesajı (isteğe bağlı); banda e-postayla gider. */
        private String message;

        public SanctionType getType() { return type; }
        public void setType(SanctionType type) { this.type = type; }
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
        public Integer getDurationMinutes() { return durationMinutes; }
        public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }
}
