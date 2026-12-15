package com.justwatch.api.exception;

/**
 * HTTP 401 Unauthorized: oturum yok ya da geçersiz. Frontend 401'de oturumu kapatır;
 * yetki eksikliği için ForbiddenException kullanın.
 * Mesaj kullanıcıya olduğu gibi gösterilir: Türkçe yazın.
 */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
