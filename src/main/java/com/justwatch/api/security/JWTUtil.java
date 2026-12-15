package com.justwatch.api.security;

import com.justwatch.api.config.JwtProperties;
import com.justwatch.api.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JWTUtil {

    private final JwtProperties jwtProperties;

    public JWTUtil(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
    }

  
    /** Token'ın verildiği andaki oturum sürümü (User.tokenVersion). */
    public static final String CLAIM_VERSION = "ver";
    /** true: bu oturum açılırken ikinci adım (e-posta kodu) geçildi. */
    public static final String CLAIM_TWO_FACTOR = "mfa";

    public String createToken(User user, boolean twoFactorPassed) {
        String secret = requireSecret();
        long ttlMs = jwtProperties.getAccessTokenTtlMs();

        return Jwts.builder()
                .setSubject(user.getEmail())
                .claim(CLAIM_VERSION, user.getTokenVersion())
                .claim(CLAIM_TWO_FACTOR, twoFactorPassed)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + ttlMs))
                .signWith(SignatureAlgorithm.HS512, secret.getBytes(StandardCharsets.UTF_8))
                .compact();
    }

   
    public boolean validateToken(String token) {
        try {
            String secret = requireSecret();
            Jwts.parser()
                    .setSigningKey(secret.getBytes(StandardCharsets.UTF_8))
                    .parseClaimsJws(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

   
    public Claims getClaims(String token) {
        String secret = requireSecret();
        return Jwts.parser()
                .setSigningKey(secret.getBytes(StandardCharsets.UTF_8))
                .parseClaimsJws(token)
                .getBody();
    }

   
    public String getUsername(String token) {
        return getClaims(token).getSubject();
    }

    private String requireSecret() {
        String secret = jwtProperties.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("app.jwt.secret is not configured");
        }
        return secret;
    }
}
