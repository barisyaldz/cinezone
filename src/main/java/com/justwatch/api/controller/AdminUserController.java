package com.justwatch.api.controller;

import com.justwatch.api.dto.AdminUserCommentDto;
import com.justwatch.api.dto.AdminUserDto;
import com.justwatch.api.dto.AdminUserWatchHistoryDto;
import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;
import com.justwatch.api.model.User;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.AdminUserService;
import com.justwatch.api.service.AuditService;
import com.justwatch.api.service.NotificationService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AdminUserService adminUserService;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public AdminUserController(AdminUserService adminUserService,
                               CurrentUserService currentUserService,
                               NotificationService notificationService,
                               AuditService auditService) {
        this.adminUserService = adminUserService;
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @GetMapping
    public ResponseEntity<Page<AdminUserDto>> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String query) {
        return ResponseEntity.ok(adminUserService.listUsers(query, page, size));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<AdminUserDto> getUser(@PathVariable Long userId) {
        return ResponseEntity.ok(adminUserService.getUser(userId));
    }

    @PatchMapping("/{userId}/role")
    public ResponseEntity<AdminUserDto> updateRole(
            @PathVariable Long userId,
            @RequestBody RoleRequest request) {
        Long callerId = currentUserService.getCurrentUserId();
        return ResponseEntity.ok(adminUserService.updateRole(callerId, userId, request.getRole()));
    }

    @PatchMapping("/{userId}/status")
    public ResponseEntity<AdminUserDto> updateStatus(
            @PathVariable Long userId,
            @RequestBody StatusRequest request) {
        Long callerId = currentUserService.getCurrentUserId();
        return ResponseEntity.ok(adminUserService.updateStatus(callerId, userId, request.getEnabled()));
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long userId) {
        Long callerId = currentUserService.getCurrentUserId();
        adminUserService.deleteUser(callerId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{userId}/message")
    public ResponseEntity<Map<String, String>> sendMessage(
            @PathVariable Long userId,
            @org.springframework.web.bind.annotation.RequestBody MessageRequest request) {
        User admin = currentUserService.getCurrentUser();
        AdminUserDto target = adminUserService.getUser(userId); // olmayan kullanıcıya bildirim yazılmasın
        String title = "Yönetici Mesajı";
        String msg = admin.getDisplayName() + " (" + admin.getEmail() + "): " + request.getMessage();
        notificationService.create(userId, "ADMIN_MESSAGE", title, msg, null);
        auditService.record(AuditAction.USER_MESSAGE,
                AuditTarget.of("USER", userId, target.getDisplayName()).about(userId),
                AuditService.detail("Mesaj", request.getMessage()));
        return ResponseEntity.ok(Map.of("message", "Mesaj gönderildi"));
    }

    @GetMapping("/{userId}/comments")
    public ResponseEntity<Page<AdminUserCommentDto>> getUserComments(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminUserService.getUserComments(userId, page, size));
    }

    @GetMapping("/{userId}/watch-history")
    public ResponseEntity<Page<AdminUserWatchHistoryDto>> getUserWatchHistory(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminUserService.getUserWatchHistory(userId, page, size));
    }

    public static class MessageRequest {
        @NotBlank @Size(min = 5, max = 1000)
        private String message;
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }

    public static class RoleRequest {
        private String role;
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
    }

    public static class StatusRequest {
        private Boolean enabled;
        public Boolean getEnabled() { return enabled; }
        public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    }
}
