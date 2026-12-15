package com.justwatch.api.exception;

import java.time.LocalDateTime;

/**
 * Kullanıcının doğrulama işlemi 24 saatliğine kilitlendi.
 * Kalan süre API yanıtında döndürülür ki ekran geri sayımı gösterebilsin.
 */
public class VerificationLockedException extends RuntimeException {

    private final LocalDateTime lockedUntil;
    private final long retryAfterSeconds;

    public VerificationLockedException(String message, LocalDateTime lockedUntil, long retryAfterSeconds) {
        super(message);
        this.lockedUntil = lockedUntil;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public LocalDateTime getLockedUntil() { return lockedUntil; }
    public long getRetryAfterSeconds() { return retryAfterSeconds; }
}
