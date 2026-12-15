package com.justwatch.api.model;

/**
 * Destek talebi türleri. Her ekip unvanı (StaffRole) bir veya daha fazla kategoriden
 * sorumludur; talep yalnızca o kategoriye bakan unvan sahiplerine bildirilir.
 * Site yöneticisi (SUPERADMIN) yine de tüm talepleri görebilir.
 */
public enum SupportCategory {
    PAYMENT("Ödeme ve Faturalandırma", "Ödeme, abonelik, iade ve fatura soruları"),
    ACCOUNT("Hesap ve Giriş", "Giriş yapamama, şifre, e-posta doğrulama, hesap silme"),
    BAN_APPEAL("Ban İtirazı", "Hesabınız veya IP adresiniz yasaklandıysa karara itiraz edin"),
    CONTENT("İçerik", "Bir film/dizi, fragman veya içerik bilgisiyle ilgili sorunlar"),
    TECHNICAL("Teknik Sorun", "Oynatma hatası, sayfa açılmıyor, uygulama hatası"),
    COMMUNITY("Topluluk ve Şikayet", "Yorumlar, mesajlar, kullanıcı davranışı, şikayet itirazı"),
    SUGGESTION("Öneri ve Geri Bildirim", "Yeni özellik veya iyileştirme önerileri"),
    OTHER("Diğer", "Yukarıdakilere uymayan konular");

    private final String label;
    private final String description;

    SupportCategory(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() { return label; }
    public String getDescription() { return description; }
}
