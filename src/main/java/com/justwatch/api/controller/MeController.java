package com.justwatch.api.controller;

import com.justwatch.api.dto.UserStatsDto;
import com.justwatch.api.model.User;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.ProfileService;
import com.justwatch.api.service.SessionService;
import com.justwatch.api.service.UserStatsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/me")
public class MeController {

    private final CurrentUserService currentUserService;
    private final ProfileService profileService;
    private final UserStatsService userStatsService;
    private final SessionService sessionService;

    @Value("${app.base-url}")
    private String baseUrl;

    public MeController(CurrentUserService currentUserService, ProfileService profileService,
                        UserStatsService userStatsService, SessionService sessionService) {
        this.currentUserService = currentUserService;
        this.profileService = profileService;
        this.userStatsService = userStatsService;
        this.sessionService = sessionService;
    }

    @GetMapping
    public ResponseEntity<MeResponse> me() {
        User u = currentUserService.getCurrentUser();
        return ResponseEntity.ok(toResponse(u));
    }

    @PatchMapping
    public ResponseEntity<MeResponse> updateMe(@Valid @RequestBody UpdateMeRequest request) {
        User updated = profileService.updateDisplayName(request.getDisplayName());
        return ResponseEntity.ok(toResponse(updated));
    }

    @PatchMapping("/password")
    public ResponseEntity<Map<String, String>> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        String token = profileService.changePassword(request.getOldPassword(), request.getNewPassword());
        return ResponseEntity.ok(Map.of("token", token));
    }

    /**
     * Oturumları kapatır. keepCurrent=true ise bu oturum yeni token'la sürer, diğer cihazların hepsi çıkar;
     * false ise bu cihaz dahil herkes çıkar ve token dönmez.
     */
    @PostMapping("/sessions/revoke")
    public ResponseEntity<Map<String, String>> revokeSessions(@RequestBody RevokeSessionsRequest request) {
        String token = sessionService.revokeAll(request.keepCurrent());
        return ResponseEntity.ok(token == null ? Map.of() : Map.of("token", token));
    }

    public record RevokeSessionsRequest(boolean keepCurrent) {}

    @PatchMapping("/avatar")
    public ResponseEntity<MeResponse> updateAvatar(@RequestBody AvatarRequest request) {
        User updated = profileService.updateAvatar(request.getAvatarUrl());
        return ResponseEntity.ok(toResponse(updated));
    }

    @PostMapping("/avatar/upload")
    public ResponseEntity<MeResponse> uploadAvatar(@RequestParam("file") MultipartFile file) {
        User updated = profileService.uploadAvatarFile(file, baseUrl);
        return ResponseEntity.ok(toResponse(updated));
    }

    @GetMapping("/stats")
    public ResponseEntity<UserStatsDto> getStats() {
        Long userId = currentUserService.getCurrentUserId();
        return ResponseEntity.ok(userStatsService.getStats(userId));
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(@Valid @RequestBody DeleteAccountRequest request) {
        profileService.deleteAccount(request.password());
        return ResponseEntity.noContent().build();
    }

    private MeResponse toResponse(User u) {
        MeResponse r = new MeResponse(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole(), u.getAvatarUrl());
        r.setCreatedAt(u.getCreatedAt());
        r.setPasswordChangedAt(u.getPasswordChangedAt());
        return r;
    }

    public static class MeResponse {
        private Long id;
        private String email;
        private String displayName;
        private String role;
        private String avatarUrl;
        private java.time.LocalDateTime createdAt;
        /** null ise şifre kayıttan beri hiç değiştirilmemiştir. */
        private java.time.LocalDateTime passwordChangedAt;

        public MeResponse() {}

        public MeResponse(Long id, String email, String displayName, String role, String avatarUrl) {
            this.id = id;
            this.email = email;
            this.displayName = displayName;
            this.role = role;
            this.avatarUrl = avatarUrl;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getDisplayName() { return displayName; }
        public void setDisplayName(String displayName) { this.displayName = displayName; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getAvatarUrl() { return avatarUrl; }
        public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
        public java.time.LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(java.time.LocalDateTime createdAt) { this.createdAt = createdAt; }
        public java.time.LocalDateTime getPasswordChangedAt() { return passwordChangedAt; }
        public void setPasswordChangedAt(java.time.LocalDateTime passwordChangedAt) { this.passwordChangedAt = passwordChangedAt; }
    }

    public record DeleteAccountRequest(@NotBlank(message = "Şifrenizi girin.") String password) {}

    public static class UpdateMeRequest {
        @NotBlank(message = "Görünen ad zorunludur.")
        @Size(min = 2, max = 50, message = "Görünen ad 2-50 karakter arasında olmalıdır.")
        private String displayName;

        public String getDisplayName() { return displayName; }
        public void setDisplayName(String displayName) { this.displayName = displayName; }
    }

    public static class ChangePasswordRequest {
        @NotBlank(message = "Mevcut şifrenizi girin.")
        private String oldPassword;

        @NotBlank(message = "Yeni şifre zorunludur.")
        @Size(min = 6, message = "Yeni şifre en az 6 karakter olmalıdır.")
        private String newPassword;

        public String getOldPassword() { return oldPassword; }
        public void setOldPassword(String oldPassword) { this.oldPassword = oldPassword; }
        public String getNewPassword() { return newPassword; }
        public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
    }

    public static class AvatarRequest {
        private String avatarUrl;

        public String getAvatarUrl() { return avatarUrl; }
        public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    }
}
