package com.justwatch.api.service;

import com.justwatch.api.exception.TooManyRequestsException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Şifre denemesi sınırı (kaba kuvvet koruması). Şifre soran herkese açık uçların hepsi
 * (giriş ve giriş sayfasındaki destek talebi) aynı sayacı kullanır; yoksa biri diğerinin
 * sınırını aşmaya yarardı.
 *
 * İki sayaç birlikte işler, pencere ilk denemeyle başlar ve WINDOW sonra sıfırlanır:
 *   - e-posta + IP başına MAX_PER_ACCOUNT: tek hesabın şifresini tahmin etme
 *   - IP başına MAX_PER_IP: aynı şifreyi çok sayıda hesapta deneme
 * Yalnız e-postaya bağlı sınır bilerek yok: olsaydı herkes, başkasının e-postasıyla yanlış
 * şifre girerek onu kendi hesabından kilitleyebilirdi.
 *
 * Sayaçlar bellektedir: backend yeniden başlayınca sıfırlanır, birden çok sunucuda paylaşılmaz.
 */
@Service
public class LoginThrottleService {

    static final int MAX_PER_ACCOUNT = 10;
    static final int MAX_PER_IP = 50;
    static final Duration WINDOW = Duration.ofMinutes(15);

    public static final String CODE_LOGIN_LOCKED = "LOGIN_LOCKED";

    private record Counter(int count, Instant resetsAt) {}

    private final Map<String, Counter> counters = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public LoginThrottleService() {
        this(Clock.systemUTC());
    }

    LoginThrottleService(Clock clock) {
        this.clock = clock;
    }

    /**
     * Denemeyi sayar; sınır dolmuşsa 429 fırlatır. Şifre kontrol edilmeden ÖNCE çağrılmalıdır:
     * sonra sayılsaydı aynı anda gönderilen yüzlerce istek sınıra takılmadan geçerdi.
     */
    public void registerAttempt(String email, String ip) {
        take(ipKey(ip), MAX_PER_IP);
        take(accountKey(email, ip), MAX_PER_ACCOUNT);
    }

    /** Şifre doğruydu: hesabın sayacı silinir, IP'den yalnız bu deneme geri verilir. */
    public void registerSuccess(String email, String ip) {
        counters.remove(accountKey(email, ip));
        // IP sayacı silinmez: saldırgan arada kendi hesabına girerek onu sıfırlayabilirdi.
        counters.computeIfPresent(ipKey(ip), (k, c) -> new Counter(Math.max(0, c.count() - 1), c.resetsAt()));
    }

    /** Şifre e-posta koduyla yenilendi: kimlik kanıtlandı, hesabın tüm IP'lerdeki kilidi kalkar. */
    public void clearAccount(String email) {
        String suffix = "|" + normalize(email);
        counters.keySet().removeIf(k -> k.startsWith("hesap|") && k.endsWith(suffix));
    }

    /** Süresi dolan sayaçlar bellekte birikmesin. */
    @Scheduled(fixedDelay = 15 * 60 * 1000)
    void purgeExpired() {
        Instant now = clock.instant();
        counters.values().removeIf(c -> !now.isBefore(c.resetsAt()));
    }

    private void take(String key, int limit) {
        Instant now = clock.instant();
        Counter updated = counters.compute(key, (k, c) -> {
            if (c == null || !now.isBefore(c.resetsAt())) return new Counter(1, now.plus(WINDOW));
            return new Counter(Math.min(c.count(), limit) + 1, c.resetsAt());
        });
        if (updated.count() > limit) {
            long seconds = Math.max(1, Duration.between(now, updated.resetsAt()).toSeconds());
            throw new TooManyRequestsException(
                    "Çok fazla hatalı giriş denemesi yapıldı. Lütfen " + (seconds + 59) / 60
                            + " dakika sonra tekrar deneyin. Şifrenizi hatırlamıyorsanız \"Şifremi Unuttum\" ile yenileyebilirsiniz.",
                    CODE_LOGIN_LOCKED, seconds);
        }
    }

    private static String accountKey(String email, String ip) {
        return "hesap|" + ip + "|" + normalize(email);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String ipKey(String ip) {
        return "ip|" + ip;
    }
}
