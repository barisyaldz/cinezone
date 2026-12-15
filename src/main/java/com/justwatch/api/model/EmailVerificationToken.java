package com.justwatch.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "email_verification_token")
public class EmailVerificationToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String token;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private boolean used;

    @Column(name = "verification_code", length = 6)
    private String verificationCode;

    /** Kodun üretildiği an. Yeniden gönderme (resend) bekleme süresi için kullanılır. */
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public EmailVerificationToken() {}

    public EmailVerificationToken(String token, User user, LocalDateTime expiresAt, String verificationCode) {
        this.token = token;
        this.user = user;
        this.expiresAt = expiresAt;
        this.verificationCode = verificationCode;
        this.used = false;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getToken() { return token; }
    public User getUser() { return user; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public boolean isUsed() { return used; }
    public String getVerificationCode() { return verificationCode; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setId(Long id) { this.id = id; }
    public void setToken(String token) { this.token = token; }
    public void setUser(User user) { this.user = user; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public void setUsed(boolean used) { this.used = used; }
    public void setVerificationCode(String verificationCode) { this.verificationCode = verificationCode; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
