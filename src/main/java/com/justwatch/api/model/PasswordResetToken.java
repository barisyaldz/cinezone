package com.justwatch.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "password_reset_token")
public class PasswordResetToken {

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

    @Column(length = 6)
    private String code;

    /**
     * Kodun geçerlilik sonu. expiresAt ten ayrıdır: kod kısa ömürlü olmalı,
     * ama kod doğrulandıktan sonra kullanıcının yeni şifreyi yazmak için
     * makul süresi olmalı. Eski kayıtlarda null olabilir.
     */
    @Column(name = "code_expires_at")
    private LocalDateTime codeExpiresAt;

    /** Kodun üretildiği an. Yeniden gönderme (resend) bekleme süresi için kullanılır. */
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    /**
     * Şifrenin bu kayıtla gerçekten değiştirildiği an.
     * Sıfırlama tamamlandıktan sonraki 24 saatlik bekleme süresi buradan hesaplanır.
     * Eski kayıtlarda null olabilir.
     */
    @Column(name = "used_at")
    private LocalDateTime usedAt;

    public PasswordResetToken() {}

    public PasswordResetToken(String token, User user, LocalDateTime expiresAt,
                              String code, LocalDateTime codeExpiresAt) {
        this.token = token;
        this.user = user;
        this.expiresAt = expiresAt;
        this.used = false;
        this.code = code;
        this.codeExpiresAt = codeExpiresAt;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getToken() { return token; }
    public User getUser() { return user; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public boolean isUsed() { return used; }
    public String getCode() { return code; }

    /** Eski kayıtlarda code_expires_at boş olabilir; o durumda token süresine düşeriz. */
    public LocalDateTime getCodeExpiresAt() { return codeExpiresAt != null ? codeExpiresAt : expiresAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUsedAt() { return usedAt; }

    public void setId(Long id) { this.id = id; }
    public void setToken(String token) { this.token = token; }
    public void setUser(User user) { this.user = user; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public void setUsed(boolean used) { this.used = used; }
    public void setCode(String code) { this.code = code; }
    public void setCodeExpiresAt(LocalDateTime codeExpiresAt) { this.codeExpiresAt = codeExpiresAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public void setUsedAt(LocalDateTime usedAt) { this.usedAt = usedAt; }
}
