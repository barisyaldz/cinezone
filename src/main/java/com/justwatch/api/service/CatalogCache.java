package com.justwatch.api.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

/**
 * Herkese aynı görünen katalog sonuçlarının kısa süreli önbelleği: ana sayfa satırları, liste
 * sayfaları ve tür listesi. Yoğun anda aynı ağır sorgu her ziyaretçi için değil, dakikada bir çalışır.
 *
 * KULLANICIYA ÖZEL VERİ KONMAZ: anahtar yalnız istek parametrelerinden oluşur, değer herkese gider.
 *
 * Yönetici film ekleyip değiştirince clear() çağrılır. Betiklerle doğrudan veritabanına yazılan
 * değişiklikler en geç TTL sonunda görünür.
 */
@Component
public class CatalogCache {

    private static final Duration TTL = Duration.ofSeconds(60);
    private static final Duration GENRES_TTL = Duration.ofMinutes(10);

    private final Cache<List<Object>, Object> entries = Caffeine.newBuilder()
            .maximumSize(500).expireAfterWrite(TTL).build();
    private final Cache<String, List<String>> genres = Caffeine.newBuilder()
            .maximumSize(1).expireAfterWrite(GENRES_TTL).build();

    /** Aynı anahtar için aynı anda gelen isteklerden yalnız biri yükler, diğerleri onu bekler. */
    @SuppressWarnings("unchecked")
    public <T> T get(List<Object> key, Supplier<T> loader) {
        return (T) entries.get(key, k -> loader.get());
    }

    public List<String> genres(Supplier<List<String>> loader) {
        return genres.get("all", k -> loader.get());
    }

    public void clear() {
        entries.invalidateAll();
        genres.invalidateAll();
    }
}
