package com.justwatch.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Kullanıcı başına 24 saatlik doğrulama kotası.
 *
 * Kota tek bir koda değil, e-posta + amaç çiftine bağlıdır; böylece kullanıcı
 * yeni kod isteyerek deneme hakkını sıfırlayamaz. Pencere ilk hareketle başlar
 * ve 24 saat sonra kendini yeniler.
 */
@Entity
@Table(
        name = "verification_throttle",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_verification_throttle_email_purpose",
                columnNames = {"email", "purpose"})
)
public class VerificationThrottle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String email;

    /** EMAIL_VERIFICATION veya PASSWORD_RESET. */
    @Column(nullable = false, length = 32)
    private String purpose;

    /** Mevcut 24 saatlik pencerenin başlangıcı. */
    @Column(name = "window_started_at", nullable = false)
    private LocalDateTime windowStartedAt;

    /** Pencere içinde gönderilen kod sayısı. */
    @Column(name = "send_count", nullable = false)
    private int sendCount;

    /** Pencere içinde yapılan kod denemesi sayısı. */
    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    /** Doluysa bu ana kadar tüm doğrulama işlemleri kapalı. */
    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    /** Kilidin sebebi — bilgilendirme mailinin ve API yanıtının metnini belirler. */
    @Column(name = "lock_reason", length = 32)
    private String lockReason;

    public VerificationThrottle() {}

    public VerificationThrottle(String email, String purpose) {
        this.email = email;
        this.purpose = purpose;
        this.windowStartedAt = LocalDateTime.now();
        this.sendCount = 0;
        this.attemptCount = 0;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPurpose() { return purpose; }
    public LocalDateTime getWindowStartedAt() { return windowStartedAt; }
    public int getSendCount() { return sendCount; }
    public int getAttemptCount() { return attemptCount; }
    public LocalDateTime getLockedUntil() { return lockedUntil; }
    public String getLockReason() { return lockReason; }

    public void setId(Long id) { this.id = id; }
    public void setEmail(String email) { this.email = email; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public void setWindowStartedAt(LocalDateTime windowStartedAt) { this.windowStartedAt = windowStartedAt; }
    public void setSendCount(int sendCount) { this.sendCount = sendCount; }
    public void setAttemptCount(int attemptCount) { this.attemptCount = attemptCount; }
    public void setLockedUntil(LocalDateTime lockedUntil) { this.lockedUntil = lockedUntil; }
    public void setLockReason(String lockReason) { this.lockReason = lockReason; }
}
