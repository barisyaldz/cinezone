package com.justwatch.api.exception;

/**
 * HTTP 403 Forbidden: kimlik var ama bu işleme yetkisi yok.
 * Mesaj kullanıcıya olduğu gibi gösterilir: Türkçe yazın.
 */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
