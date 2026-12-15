package com.justwatch.api.model;

/**
 * Adminlerin kullanıcıya uygulayabildiği yaptırımlar.
 * TIMEOUT hem yorum hem mesaj yasağıdır; BAN hesaba girişi tamamen kapatır.
 * IP_BAN hesabı süresiz yasaklar ve kullanıcının giriş yaptığı tüm IP adreslerini de yasaklar:
 * o adreslerden yeni hesap açılamaz, admin olmayan hiçbir hesapla giriş yapılamaz.
 */
public enum SanctionType {
    WARNING("Uyarı"),
    COMMENT_BAN("Yorum yasağı"),
    MESSAGE_BAN("Mesaj yasağı"),
    TIMEOUT("Susturma (timeout)"),
    BAN("Hesap yasağı"),
    IP_BAN("IP yasağı");

    private final String label;

    SanctionType(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }

    /** Uyarı anlık bir bildirimdir; süresi ve "aktif" hâli yoktur. */
    public boolean isRestriction() { return this != WARNING; }
}
