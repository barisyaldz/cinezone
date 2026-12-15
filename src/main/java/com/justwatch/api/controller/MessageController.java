package com.justwatch.api.controller;

import com.justwatch.api.dto.ConversationDto;
import com.justwatch.api.dto.MessageDto;
import com.justwatch.api.dto.SendMessageRequestDto;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/me/messages")
public class MessageController {

    private final MessageService messageService;
    private final CurrentUserService currentUserService;

    public MessageController(MessageService messageService, CurrentUserService currentUserService) {
        this.messageService = messageService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/conversations")
    public ResponseEntity<List<ConversationDto>> getConversations() {
        return ResponseEntity.ok(messageService.getConversations(currentUserService.getCurrentUserId()));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Long>> getUnreadCount() {
        return ResponseEntity.ok(Map.of("count", messageService.getUnreadCount(currentUserService.getCurrentUserId())));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<List<MessageDto>> getMessages(
            @PathVariable Long userId,
            @RequestParam(required = false) Long before) {
        return ResponseEntity.ok(messageService.getMessages(currentUserService.getCurrentUserId(), userId, before));
    }

    @PostMapping("/{userId}/typing")
    public ResponseEntity<Void> typing(@PathVariable Long userId) {
        messageService.typing(currentUserService.getCurrentUserId(), userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{userId}")
    public ResponseEntity<MessageDto> sendMessage(
            @PathVariable Long userId,
            @Valid @RequestBody SendMessageRequestDto request) {
        return ResponseEntity.ok(messageService.sendMessage(currentUserService.getCurrentUserId(), userId, request.getContent()));
    }

    @DeleteMapping("/{messageId}")
    public ResponseEntity<Void> deleteMessage(@PathVariable Long messageId) {
        messageService.deleteMessage(messageId, currentUserService.getCurrentUserId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/block/{userId}")
    public ResponseEntity<Void> blockUser(@PathVariable Long userId) {
        messageService.blockUser(currentUserService.getCurrentUserId(), userId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/block/{userId}")
    public ResponseEntity<Void> unblockUser(@PathVariable Long userId) {
        messageService.unblockUser(currentUserService.getCurrentUserId(), userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/block/{userId}")
    public ResponseEntity<Map<String, Boolean>> isBlocked(@PathVariable Long userId) {
        return ResponseEntity.ok(Map.of("blocked", messageService.isBlockedByMe(currentUserService.getCurrentUserId(), userId)));
    }
}
