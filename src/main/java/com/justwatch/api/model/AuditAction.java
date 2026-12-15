package com.justwatch.api.model;

/**
 * İşlem geçmişine yazılan yönetici işlemleri. Veritabanında adıyla (metin olarak) tutulur;
 * kullanılmış bir değerin adı değiştirilirse eski kayıtların etiketi kaybolur.
 */
public enum AuditAction {

    ADMIN_LOGIN(Group.SESSION, "Yönetici girişi"),

    USER_ROLE(Group.USER, "Rol değiştirildi"),
    USER_ENABLE(Group.USER, "Hesap aktifleştirildi"),
    USER_DISABLE(Group.USER, "Hesap devre dışı bırakıldı"),
    USER_DELETE(Group.USER, "Kullanıcı silindi"),
    USER_MESSAGE(Group.USER, "Kullanıcıya bildirim gönderildi"),

    SANCTION_APPLY(Group.SANCTION, "Yaptırım uygulandı"),
    SANCTION_REVOKE(Group.SANCTION, "Yaptırım kaldırıldı"),

    COMMENT_DELETE(Group.COMMENT, "Yorum silindi"),
    COMMENT_SPOILER_ON(Group.COMMENT, "Yorum spoiler olarak işaretlendi"),
    COMMENT_SPOILER_OFF(Group.COMMENT, "Spoiler işareti kaldırıldı"),

    REPORT_RESOLVE(Group.REPORT, "Şikâyet sonuçlandırıldı"),

    SUPPORT_REPLY(Group.SUPPORT, "Destek talebi yanıtlandı"),
    SUPPORT_CLOSE(Group.SUPPORT, "Destek talebi kapatıldı"),
    STAFF_ROLE_CREATE(Group.SUPPORT, "Ekip unvanı oluşturuldu"),
    STAFF_ROLE_UPDATE(Group.SUPPORT, "Ekip unvanı düzenlendi"),
    STAFF_ROLE_DELETE(Group.SUPPORT, "Ekip unvanı silindi"),
    STAFF_ROLE_ASSIGN(Group.SUPPORT, "Ekip unvanları atandı"),

    VIDEO_CREATE(Group.VIDEO, "Film eklendi"),
    VIDEO_UPDATE(Group.VIDEO, "Film düzenlendi"),
    VIDEO_DELETE(Group.VIDEO, "Film silindi"),
    VIDEO_IMPORT(Group.VIDEO, "TMDB'den film eklendi"),
    GENRE_REPLACE(Group.VIDEO, "Tür adı değiştirildi"),

    TAG_CREATE(Group.GAME, "Unvan oluşturuldu"),
    TAG_UPDATE(Group.GAME, "Unvan düzenlendi"),
    TAG_DELETE(Group.GAME, "Unvan silindi"),
    TAG_ASSIGN(Group.GAME, "Unvan verildi"),
    TAG_UNASSIGN(Group.GAME, "Unvan geri alındı"),
    QUEST_CREATE(Group.GAME, "Görev oluşturuldu"),
    QUEST_UPDATE(Group.GAME, "Görev düzenlendi"),
    QUEST_ENABLE(Group.GAME, "Görev başlatıldı"),
    QUEST_DISABLE(Group.GAME, "Görev durduruldu"),
    QUEST_DELETE(Group.GAME, "Görev silindi"),

    /** Kendi kaydını yazmayan bir yönetici ucu çağrıldı (AuditFallbackConfig). */
    OTHER(Group.OTHER, "Diğer işlem");

    public enum Group {
        USER("Kullanıcılar"),
        SANCTION("Yaptırımlar"),
        COMMENT("Yorumlar"),
        REPORT("Şikâyetler"),
        SUPPORT("Destek"),
        VIDEO("Filmler"),
        GAME("Görev ve unvanlar"),
        SESSION("Girişler"),
        OTHER("Diğer");

        private final String label;

        Group(String label) { this.label = label; }

        public String getLabel() { return label; }
    }

    private final Group group;
    private final String label;

    AuditAction(Group group, String label) {
        this.group = group;
        this.label = label;
    }

    public Group getGroup() { return group; }
    public String getLabel() { return label; }
}
