package com.justwatch.api.service;

import com.justwatch.api.security.ClientIpResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IP adresinden yaklaşık konum bulur.
 *
 * Tasarım notları:
 *  - Sonuç IP başına bellekte önbelleklenir; aynı IP için tekrar dis servise gidilmez.
 *  - Çağrı her zaman async is parçacığında yapılmalıdır (bkz. LoginNotificationService);
 *    giriş isteği bu ağ çağrısını beklemez.
 *  - Servis erişilemezse veya kapalıysa "Bilinmiyor" döner, akış bozulmaz.
 *
 * GIZLILIK: varsayılan sağlayıcı dis bir servistir, yani kullanıcı IP leri üçüncü
 * tarafa gider. Bunu istemiyorsan app.geoip.enabled=false yap ya da MaxMind GeoLite2
 * mmdb dosyasıyla yerel (offline) çöz.
 */
@Service
public class GeoIpService {

    private static final Logger log = LoggerFactory.getLogger(GeoIpService.class);

    private static final String UNKNOWN = "Bilinmiyor";
    private static final String LOCAL = "Yerel ağ";
    private static final int CACHE_LIMIT = 5_000;

    private final RestTemplate restTemplate;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    @Value("${app.geoip.enabled:true}")
    private boolean enabled;

    @Value("${app.geoip.url:http://ip-api.com/json/{ip}?fields=status,country,city&lang=tr}")
    private String lookupUrl;

    public GeoIpService(RestTemplateBuilder builder) {
        this.restTemplate = builder
                .connectTimeout(Duration.ofSeconds(2))
                .readTimeout(Duration.ofSeconds(3))
                .build();
    }

    /** Örnek: "Mersin, Türkiye". Bulunamazsa "Bilinmiyor". */
    public String describe(String ip) {
        if (ip == null || ip.isBlank()) {
            return UNKNOWN;
        }
        if (ClientIpResolver.isPrivate(ip)) {
            return LOCAL;
        }
        if (!enabled) {
            return UNKNOWN;
        }

        String cached = cache.get(ip);
        if (cached != null) {
            return cached;
        }

        String resolved = lookup(ip);

        // Sınırsız büyümeyi engelle: dolduysa baştan başla.
        if (cache.size() >= CACHE_LIMIT) {
            cache.clear();
        }
        cache.put(ip, resolved);
        return resolved;
    }

    @SuppressWarnings("unchecked")
    private String lookup(String ip) {
        try {
            Map<String, Object> body = restTemplate.getForObject(lookupUrl, Map.class, ip);
            if (body == null || !"success".equals(body.get("status"))) {
                return UNKNOWN;
            }

            String city = asText(body.get("city"));
            String country = asText(body.get("country"));

            if (city != null && country != null) {
                return city + ", " + country;
            }
            if (country != null) {
                return country;
            }
            return UNKNOWN;
        } catch (RuntimeException e) {
            log.debug("Konum sorgusu başarısız: {}", ip, e);
            return UNKNOWN;
        }
    }

    private static String asText(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? null : text;
    }
}
