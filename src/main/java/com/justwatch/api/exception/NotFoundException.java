package com.justwatch.api.exception;

/**
 * HTTP 404 Not Found: aranan kayıt yok.
 * Mesaj kullanıcıya olduğu gibi gösterilir: Türkçe yazın.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
