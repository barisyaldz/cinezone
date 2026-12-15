package com.justwatch.api.model;

/** OPEN: ekibin yanıtı bekleniyor. ANSWERED: kullanıcının dönüşü bekleniyor. */
public enum SupportStatus {
    OPEN("Yanıt Bekliyor"),
    ANSWERED("Yanıtlandı"),
    CLOSED("Kapatıldı");

    private final String label;

    SupportStatus(String label) { this.label = label; }

    public String getLabel() { return label; }
}
