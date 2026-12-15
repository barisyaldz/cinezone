package com.justwatch.api.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Destek talebi sistemi için yanıt/istek gövdeleri. */
public final class SupportDtos {

    private SupportDtos() {}

    public record CategoryDto(String code, String label, String description) {}

    public record TicketDto(
            Long id,
            String category,
            String categoryLabel,
            String subject,
            String status,
            String statusLabel,
            Long userId,
            String userDisplayName,
            String userEmail,
            Long assignedStaffId,
            String assignedStaffName,
            boolean userUnread,
            LocalDateTime createdAt,
            LocalDateTime lastMessageAt,
            LocalDateTime closedAt
    ) {}

    public record MessageDto(
            Long id,
            Long senderId,
            String senderName,
            String senderAvatarUrl,
            boolean fromStaff,
            boolean own,
            String content,
            LocalDateTime createdAt
    ) {}

    public record TicketDetailDto(TicketDto ticket, List<MessageDto> messages, boolean canReply) {}

    /** Bir ekip üyesi (ADMIN / SUPERADMIN) ve taşıdığı ekip unvanları (site yöneticisi ekranı). */
    public record StaffDto(Long userId, String displayName, String email, String role, List<Long> roleIds) {}

    /** Ekip unvanı: hangi kategorilere baktığı ve kaç kişinin taşıdığı. */
    public record StaffRoleDto(Long id, String name, String color, String emoji, List<String> categories, int memberCount) {}
}
