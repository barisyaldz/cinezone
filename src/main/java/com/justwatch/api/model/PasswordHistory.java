package com.justwatch.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Kullanıcının bugüne kadar kullandığı şifrelerin hash'leri. Yeni şifre bunlardan
 * biriyle eşleşirse reddedilir. Düz metin şifre ASLA tutulmaz, sadece BCrypt hash.
 */
@Entity
@Table(name = "password_history", indexes = @Index(name = "idx_password_history_user", columnList = "user_id, created_at"))
public class PasswordHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public PasswordHistory() {}

    public PasswordHistory(Long userId, String passwordHash) {
        this.userId = userId;
        this.passwordHash = passwordHash;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
