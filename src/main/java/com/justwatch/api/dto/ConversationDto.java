package com.justwatch.api.dto;

import java.time.LocalDateTime;

public class ConversationDto {
    private Long userId;
    private String displayName;
    private String avatarUrl;
    private String lastMessage;
    private LocalDateTime lastMessageAt;
    private int unreadCount;
    private boolean admin;
    private boolean blocked;
    /** Son mesajı ben mi yazdım ve karşı taraf okudu mu (listedeki tik işareti). */
    private boolean lastMessageOwn;
    private boolean lastMessageRead;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    public String getLastMessage() { return lastMessage; }
    public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }
    public LocalDateTime getLastMessageAt() { return lastMessageAt; }
    public void setLastMessageAt(LocalDateTime lastMessageAt) { this.lastMessageAt = lastMessageAt; }
    public int getUnreadCount() { return unreadCount; }
    public void setUnreadCount(int unreadCount) { this.unreadCount = unreadCount; }
    public boolean isAdmin() { return admin; }
    public void setAdmin(boolean admin) { this.admin = admin; }
    public boolean isLastMessageOwn() { return lastMessageOwn; }
    public void setLastMessageOwn(boolean v) { this.lastMessageOwn = v; }
    public boolean isLastMessageRead() { return lastMessageRead; }
    public void setLastMessageRead(boolean v) { this.lastMessageRead = v; }
    public boolean isBlocked() { return blocked; }
    public void setBlocked(boolean blocked) { this.blocked = blocked; }
}
