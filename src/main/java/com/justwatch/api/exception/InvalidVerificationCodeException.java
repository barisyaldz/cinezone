package com.justwatch.api.exception;

/**
 * Hatalı doğrulama kodu. Kalan deneme hakkı API yanıtında döndürülür ki
 * doğrulama ekranı kullanıcıya "kalan hak" bilgisini gösterebilsin.
 */
public class InvalidVerificationCodeException extends RuntimeException {

    private final Integer remainingAttempts;

    public InvalidVerificationCodeException(String message, Integer remainingAttempts) {
        super(message);
        this.remainingAttempts = remainingAttempts;
    }

    public Integer getRemainingAttempts() {
        return remainingAttempts;
    }
}
