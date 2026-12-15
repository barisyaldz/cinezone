package com.justwatch.api.model;

/**
 * Görev türleri. İlerleme mevcut tablolardan canlı hesaplanır (ayrı sayaç tutulmaz),
 * bu yüzden görev eklenmeden önce yapılan işlemler de sayılır.
 *
 * genreFilter = true olan türlerde görev bir film türüyle sınırlanabilir
 * (örn. "Korku filmlerinden 100 saat izle").
 *
 * MESSAGE_PARTNERS yalnızca karşılıklı sohbetleri sayar (karşı taraf cevap vermiş olmalı),
 * böylece rastgele kişilere spam mesaj atarak görev tamamlanamaz.
 * MESSAGE_POINTS: karşılıklı sohbetlerde gönderilen her 100 mesaj = 1 sohbet puanı (aynı
 * kişiye 2 sn'de en fazla 1 mesaj, bkz. MessageService).
 *
 * COMMENT_COUNT yalnız ana yorumları sayar: yanıtlar ve gereksiz bulunan yorumlar
 * ("aaaaa", bkz. CommentQualityClassifier) sayılmaz.
 * MUST_WATCH_COUNT: "Mutlaka İzlemelisin" listesine eklenen film (eklemek için filmin %75'i
 * izlenmiş olmalı). Eski "izleme listesine ekle" türünün yerini aldı; izleme listesi
 * "sonra izleyeceğim" listesi olduğu için görev ölçüsü olarak anlamsızdı.
 *
 * NOT: Platformda arkadaşlık sistemi yok. "X kişiyle arkadaş ol" görevi arkadaşlık
 * özelliği eklenince FRIEND_COUNT olarak eklenmeli; şimdilik en yakın karşılığı
 * MESSAGE_PARTNERS (karşılıklı sohbet).
 */
public enum QuestType {
    WATCH_HOURS("Film izlesin (saat)", "saat", "⏱️", true),
    FILMS_WATCHED("Farklı film izlesin", "film", "🎬", true),
    COMMENT_COUNT("Yorum yapsın", "yorum", "💬", true),
    LIKE_COUNT("Film beğensin", "beğeni", "❤️", true),
    RATING_COUNT("Film puanlasın", "puan", "⭐", true),
    MUST_WATCH_COUNT("Mutlaka İzlemelisin listesine eklesin", "film", "📌", true),
    MESSAGE_PARTNERS("Karşılıklı sohbet etsin", "kişi", "✉️", false),
    MESSAGE_POINTS("Sohbet puanı kazansın", "puan", "🗨️", false);

    private final String label;
    private final String unit;
    private final String emoji;
    private final boolean genreFilter;

    QuestType(String label, String unit, String emoji, boolean genreFilter) {
        this.label = label;
        this.unit = unit;
        this.emoji = emoji;
        this.genreFilter = genreFilter;
    }

    public String getLabel() { return label; }
    public String getUnit() { return unit; }
    public String getEmoji() { return emoji; }
    public boolean isGenreFilter() { return genreFilter; }
}
