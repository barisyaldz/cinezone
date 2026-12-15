package com.justwatch.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Başarılı giriş kaydı. Hem kullanıcıya gönderilen bildirimin kaynağı,
 * hem de şüpheli hareketin sonradan incelenmesi için tutulur.
 *
 * KVKK notu: IP kişisel veridir. Saklama süresi belirlenmeli ve eski
 * kayıtlar düzenli olarak silinmelidir.
 */
@Entity
@Table(name = "login_history", indexes = {
        @Index(name = "idx_login_history_user_created", columnList = "user_id, created_at")
})
public class LoginHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(length = 128)
    private String location;

    @Column(name = "user_agent", length = 512)
    private String userAgent;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public LoginHistory() {}

    public LoginHistory(Long userId, String ipAddress, String location, String userAgent) {
        this.userId = userId;
        this.ipAddress = ipAddress;
        this.location = location;
        this.userAgent = userAgent;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getIpAddress() { return ipAddress; }
    public String getLocation() { return location; }
    public String getUserAgent() { return userAgent; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setId(Long id) { this.id = id; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
    public void setLocation(String location) { this.location = location; }
    public void setUserAgent(String userAgent) { this.userAgent = userAgent; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
