package com.justwatch.api.exception;

/**
 * HTTP 429 ile karşılanması gereken hız sınırlama / kaba kuvvet koruma hataları.
 *
 * code: ekranın durumu ayırt etmesi için makine okunur sebep (örn. CODE_ALREADY_SENT).
 * retryAfterSeconds: sunucudaki GERÇEK kalan süre. İstemci kendi sayacını buna göre
 * kurar; böylece başka sekme/cihazda başlatılan bekleme süresi doğru görünür.
 */
public class TooManyRequestsException extends RuntimeException {

    public static final String CODE_ALREADY_SENT = "CODE_ALREADY_SENT";
    public static final String PASSWORD_RESET_COOLDOWN = "PASSWORD_RESET_COOLDOWN";

    private final String code;
    private final long retryAfterSeconds;

    public TooManyRequestsException(String message) {
        this(message, null, 0);
    }

    public TooManyRequestsException(String message, String code, long retryAfterSeconds) {
        super(message);
        this.code = code;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public String getCode() { return code; }
    public long getRetryAfterSeconds() { return retryAfterSeconds; }
}
