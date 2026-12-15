package com.justwatch.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "messages",
        indexes = {
                // Okunmamış mesaj sayacı ve gönderen bazında gruplama
                @Index(name = "ix_messages_receiver_read", columnList = "receiver_id, is_read"),
                // Konuşma sorgusu iki yönü de tarar
                @Index(name = "ix_messages_sender_receiver", columnList = "sender_id, receiver_id"),
                @Index(name = "ix_messages_receiver_sender", columnList = "receiver_id, sender_id")
        }
)
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sender_id", nullable = false)
    private Long senderId;

    @Column(name = "receiver_id", nullable = false)
    private Long receiverId;

    @Column(nullable = false, length = 2000)
    private String content;

    @Column(name = "created_at", nullable = false)	
    private LocalDateTime createdAt;

    @Column(name = "is_read", nullable = false)
    private Boolean isRead = false;

    @Column(name = "is_deleted_by_sender", nullable = false)
    private Boolean isDeletedBySender = false;

    @Column(name = "is_deleted_by_receiver", nullable = false)
    private Boolean isDeletedByReceiver = false;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSenderId() { return senderId; }
    public void setSenderId(Long senderId) { this.senderId = senderId; }
    public Long getReceiverId() { return receiverId; }
    public void setReceiverId(Long receiverId) { this.receiverId = receiverId; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Boolean getIsRead() { return isRead; }
    public void setIsRead(Boolean isRead) { this.isRead = isRead; }
    public Boolean getIsDeletedBySender() { return isDeletedBySender; }
    public void setIsDeletedBySender(Boolean v) { this.isDeletedBySender = v; }
    public Boolean getIsDeletedByReceiver() { return isDeletedByReceiver; }
    public void setIsDeletedByReceiver(Boolean v) { this.isDeletedByReceiver = v; }
}
