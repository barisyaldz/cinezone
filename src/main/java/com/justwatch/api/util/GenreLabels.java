package com.justwatch.api.util;

import java.util.Map;

/**
 * TMDB'den gelen İngilizce tür adlarının Türkçe karşılıkları. Veritabanında
 * İngilizce değer saklanır; yalnızca ekranda ve bildirimlerde Türkçesi gösterilir.
 */
public final class GenreLabels {

    private static final Map<String, String> TR = Map.ofEntries(
            Map.entry("action", "Aksiyon"),
            Map.entry("adventure", "Macera"),
            Map.entry("animation", "Animasyon"),
            Map.entry("comedy", "Komedi"),
            Map.entry("crime", "Suç"),
            Map.entry("documentary", "Belgesel"),
            Map.entry("drama", "Dram"),
            Map.entry("family", "Aile"),
            Map.entry("fantasy", "Fantastik"),
            Map.entry("history", "Tarih"),
            Map.entry("horror", "Korku"),
            Map.entry("music", "Müzik"),
            Map.entry("mystery", "Gizem"),
            Map.entry("romance", "Romantik"),
            Map.entry("science fiction", "Bilim Kurgu"),
            Map.entry("tv movie", "TV Filmi"),
            Map.entry("thriller", "Gerilim"),
            Map.entry("war", "Savaş"),
            Map.entry("western", "Vahşi Batı"));

    private GenreLabels() {}

    /** Bilinmeyen türlerde değerin kendisini döndürür. */
    public static String tr(String genre) {
        if (genre == null) return null;
        return TR.getOrDefault(genre.trim().toLowerCase(java.util.Locale.ROOT), genre.trim());
    }
}
