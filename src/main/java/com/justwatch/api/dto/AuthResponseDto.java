package com.justwatch.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

public class AuthResponseDto {

    private Long id;
    private String email;
    private String displayName;
    private String role;
    private String token;
    private String avatarUrl;
    /** Dolu ise giriş tamamlanmadı: token yoktur, e-postadaki kodla POST /api/auth/login/verify çağrılmalıdır. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private TwoFactorChallenge twoFactor;

    /** email: kodun gittiği adresin maskeli hali. */
    public record TwoFactorChallenge(String challengeToken, String email, long expiresInSeconds, long resendInSeconds) {}

    public AuthResponseDto() {
    }

    public static AuthResponseDto pendingTwoFactor(TwoFactorChallenge challenge) {
        AuthResponseDto dto = new AuthResponseDto();
        dto.twoFactor = challenge;
        return dto;
    }

    public TwoFactorChallenge getTwoFactor() {
        return twoFactor;
    }

    public AuthResponseDto(Long id, String email, String displayName, String role, String token) {
        this.id = id;
        this.email = email;
        this.displayName = displayName;
        this.role = role;
        this.token = token;
    }

    public AuthResponseDto(Long id, String email, String displayName, String role, String token, String avatarUrl) {
        this(id, email, displayName, role, token);
        this.avatarUrl = avatarUrl;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }
}