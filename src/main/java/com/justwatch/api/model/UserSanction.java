package com.justwatch.api.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Bir kullanıcıya uygulanan yaptırım (uyarı, yorum/mesaj yasağı, timeout, ban).
 * Kayıtlar silinmez: kaldırılan yaptırım revokedAt ile işaretlenir, geçmiş korunur.
 * expiresAt null ise süresizdir (uyarıda anlamsızdır).
 *
 * type düz metin tutulur (@Enumerated değil): Hibernate enum kolonlarına CHECK kısıtı
 * koyuyor ve yeni bir tür eklemek kısıtı elle düşürmeyi gerektiriyor (bkz. SchemaPatches).
 */
@Entity
@Table(name = "user_sanctions",
        indexes = @Index(name = "idx_user_sanctions_user", columnList = "user_id, created_at"))
public class UserSanction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 20)
    private String type;

    @Column(length = 500)
    private String reason;

    /** Yöneticinin kullanıcıya yazdığı mesaj (isteğe bağlı); ban e-postasında sebepten ayrı gösterilir. */
    @Column(name = "user_message", length = 1000)
    private String userMessage;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "revoked_by")
    private Long revokedBy;

    /** Kaldıran yöneticinin kullanıcıya mesajı (isteğe bağlı); "hesabınız aktif edildi" e-postasında gider. */
    @Column(name = "revoke_message", length = 1000)
    private String revokeMessage;

    public UserSanction() {}

    public UserSanction(Long userId, SanctionType type, String reason, Long createdBy,
                        LocalDateTime createdAt, LocalDateTime expiresAt) {
        this.userId = userId;
        this.type = type.name();
        this.reason = reason;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    /** Kaldırılmamış, süresi dolmamış kısıtlama mı? Uyarı hiçbir zaman aktif değildir. */
    public boolean isActiveAt(LocalDateTime now) {
        return getType().isRestriction() && revokedAt == null && (expiresAt == null || expiresAt.isAfter(now));
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public SanctionType getType() { return SanctionType.valueOf(type); }
    public String getReason() { return reason; }
    public String getUserMessage() { return userMessage; }
    public void setUserMessage(String userMessage) { this.userMessage = userMessage; }
    public Long getCreatedBy() { return createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public LocalDateTime getRevokedAt() { return revokedAt; }
    public Long getRevokedBy() { return revokedBy; }
    public String getRevokeMessage() { return revokeMessage; }

    public void revoke(Long by, LocalDateTime at) {
        revoke(by, at, null);
    }

    public void revoke(Long by, LocalDateTime at, String message) {
        this.revokedBy = by;
        this.revokedAt = at;
        this.revokeMessage = message;
    }
}
