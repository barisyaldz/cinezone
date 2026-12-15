package com.justwatch.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Yönetici girişinin yarım kalmış hali: şifre doğru, e-postadaki kod bekleniyor.
 * Anahtar ve kod yalnız özet (SHA-256) olarak tutulur; veritabanını gören biri girişi tamamlayamaz.
 */
@Entity
@Table(name = "login_challenges", indexes = {
        @Index(name = "idx_login_challenges_token", columnList = "token_hash", unique = true),
        @Index(name = "idx_login_challenges_user", columnList = "user_id, created_at")
})
public class LoginChallenge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "last_sent_at", nullable = false)
    private LocalDateTime lastSentAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    /** Harcanan deneme sayısı. Yeni kod istemek sıfırlamaz. */
    @Column(nullable = false)
    private int attempts;

    @Column(name = "send_count", nullable = false)
    private int sendCount;

    @Column(nullable = false)
    private boolean used;

    public LoginChallenge() {}

    public LoginChallenge(Long userId, String tokenHash, String codeHash, LocalDateTime now, LocalDateTime expiresAt) {
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.codeHash = codeHash;
        this.createdAt = now;
        this.lastSentAt = now;
        this.expiresAt = expiresAt;
        this.sendCount = 1;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public String getTokenHash() { return tokenHash; }
    public String getCodeHash() { return codeHash; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getLastSentAt() { return lastSentAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public int getAttempts() { return attempts; }
    public int getSendCount() { return sendCount; }
    public boolean isUsed() { return used; }
}
