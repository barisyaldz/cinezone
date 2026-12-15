package com.justwatch.api.service;

/**
 * Bir yorumun "gereksiz" (anlamsız, spam) olup olmadığına karar verir; örn. "aaaaa",
 * "asdasdasd", "....". Gereksiz yorum yayınlanır ama görev ilerlemesine sayılmaz.
 *
 * Şu an kural tabanlı bir uygulama var ({@link RuleBasedCommentQualityClassifier}).
 * İleride bir model eklenince bu arayüzü uygulayan yeni bir bean yazılıp @Primary yapılır
 * (ya da kural tabanlıdaki @Component kaldırılır); çağıran kod değişmez. Kararı kimin
 * verdiği {@link Verdict#source()} ile yoruma yazılır, böylece model gelince eski yorumlar
 * "rules-v1" olanlar seçilip yeniden değerlendirilebilir.
 */
public interface CommentQualityClassifier {

    Verdict classify(String text);

    /**
     * lowQuality: gereksiz yorum mu; reason: neden (yönetici için, kullanıcıya gösterilmez);
     * source: kararı veren sınıflandırıcı ve sürümü, örn. "rules-v1", "model-2026-11".
     */
    record Verdict(boolean lowQuality, String reason, String source) {}
}
