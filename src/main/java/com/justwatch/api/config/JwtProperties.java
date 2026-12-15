package com.justwatch.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;


@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

  
    private String secret;

    
    private long accessTokenTtlMs = 900_000L;

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getAccessTokenTtlMs() {
        return accessTokenTtlMs;
    }

    public void setAccessTokenTtlMs(long accessTokenTtlMs) {
        this.accessTokenTtlMs = accessTokenTtlMs;
    }
}
