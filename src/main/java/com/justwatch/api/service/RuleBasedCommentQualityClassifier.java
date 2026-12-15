package com.justwatch.api.service;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Model gelene kadar kullanılan basit kurallar. Bilerek temkinli: yalnız bariz anlamsız
 * yorumları işaretler ("aaaaa", "asdasdasd", "hahahaha", "sdfghjk", "..."), kısa ama gerçek
 * yorumlara ("iyi", "harika film") dokunmaz. Yanlış pozitif, gerçek yorumu görevden düşürür.
 */
@Component
public class RuleBasedCommentQualityClassifier implements CommentQualityClassifier {

    static final String SOURCE = "rules-v1";
    private static final Locale TR = Locale.forLanguageTag("tr");
    private static final String VOWELS = "aeıioöuüâîû";

    @Override
    public Verdict classify(String text) {
        String letters = lettersOf(text);
        if (letters.length() < 2) return low("harf yok ya da çok az");
        if (letters.length() >= 4 && distinct(letters) <= 2) return low("bir-iki harfin tekrarı");
        if (letters.length() >= 5 && dominantShare(letters) >= 0.6) return low("tek harf baskın");
        if (isRepeatedPattern(letters)) return low("kısa kalıbın tekrarı");
        if (letters.length() >= 5 && letters.chars().noneMatch(ch -> VOWELS.indexOf(ch) >= 0)) {
            return low("sesli harf yok (klavye karalaması)");
        }
        return new Verdict(false, null, SOURCE);
    }

    private static Verdict low(String reason) {
        return new Verdict(true, reason, SOURCE);
    }

    /** Yalnız harfler, küçük harfe çevrilmiş (boşluk, rakam, noktalama, emoji atılır). */
    static String lettersOf(String text) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder();
        text.toLowerCase(TR).codePoints().filter(Character::isLetter).forEach(sb::appendCodePoint);
        return sb.toString();
    }

    private static long distinct(String s) {
        return s.chars().distinct().count();
    }

    private static double dominantShare(String s) {
        Map<Integer, Integer> counts = new HashMap<>();
        s.chars().forEach(c -> counts.merge(c, 1, Integer::sum));
        int max = counts.values().stream().max(Integer::compare).orElse(0);
        return (double) max / s.length();
    }

    /** "asdasdasd", "hahaha": 1-4 harflik bir kalıbın en az 3 kez art arda tekrarı (tüm metin). */
    private static boolean isRepeatedPattern(String s) {
        for (int len = 1; len <= 4; len++) {
            if (s.length() < len * 3) break;
            String unit = s.substring(0, len);
            boolean all = true;
            for (int i = len; i < s.length() && all; i++) {
                all = s.charAt(i) == unit.charAt(i % len);
            }
            if (all) return true;
        }
        return false;
    }
}
