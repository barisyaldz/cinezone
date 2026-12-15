package com.justwatch.api.service;

import com.justwatch.api.exception.TooManyRequestsException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Yanıt ve şikâyet gibi kullanıcı işlemlerinde hız sınırı. Kısa sınır seri gönderimi (spam), uzun
 * sınır gün boyu süren kötüye kullanımı durdurur; normal kullanan biri ikisine de ulaşmaz.
 *
 * Yalnız geçerli istekler sayılır: take(), diğer kontrollerden sonra, kayıttan hemen önce çağrılır.
 * Sayaçlar bellektedir (tek sunucu; LoginThrottleService ile aynı).
 */
@Service
public class ActionThrottleService {

    public enum Action {
        REPLY(5, Duration.ofMinutes(1), 60, Duration.ofHours(1), "Çok hızlı yanıt yazıyorsunuz."),
        REPORT(5, Duration.ofMinutes(10), 20, Duration.ofHours(24), "Kısa sürede çok fazla şikâyet gönderdiniz.");

        final int burst;
        final Duration burstWindow;
        final int total;
        final Duration totalWindow;
        final String message;

        Action(int burst, Duration burstWindow, int total, Duration totalWindow, String message) {
            this.burst = burst;
            this.burstWindow = burstWindow;
            this.total = total;
            this.totalWindow = totalWindow;
            this.message = message;
        }
    }

    public static final String CODE_TOO_FAST = "ACTION_TOO_FAST";

    private record Key(Action action, Long userId) {}

    private final Map<Key, Deque<Instant>> history = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public ActionThrottleService() {
        this(Clock.systemUTC());
    }

    ActionThrottleService(Clock clock) {
        this.clock = clock;
    }

    /** İşlemi sayar; sınır doluysa saymadan 429 fırlatır. */
    public void take(Action action, Long userId) {
        Instant now = clock.instant();
        Instant[] retryAt = new Instant[1];
        history.compute(new Key(action, userId), (key, old) -> {
            Deque<Instant> times = old == null ? new ArrayDeque<>() : old;
            while (!times.isEmpty() && !times.peekFirst().plus(action.totalWindow).isAfter(now)) times.pollFirst();

            Instant burstStart = now.minus(action.burstWindow);
            Instant[] recent = times.stream().filter(t -> t.isAfter(burstStart)).toArray(Instant[]::new);
            if (times.size() >= action.total) retryAt[0] = times.peekFirst().plus(action.totalWindow);
            else if (recent.length >= action.burst) retryAt[0] = recent[recent.length - action.burst].plus(action.burstWindow);
            else times.addLast(now);
            return times;
        });
        if (retryAt[0] != null) {
            long seconds = Math.max(1, Duration.between(now, retryAt[0]).toSeconds() + 1);
            throw new TooManyRequestsException(action.message + " Lütfen " + humanize(seconds) + " sonra tekrar deneyin.",
                    CODE_TOO_FAST, seconds);
        }
    }

    private static String humanize(long seconds) {
        if (seconds < 60) return seconds + " saniye";
        long minutes = (seconds + 59) / 60;
        return minutes < 60 ? minutes + " dakika" : (minutes + 59) / 60 + " saat";
    }

    @Scheduled(fixedDelay = 60 * 60 * 1000L)
    void purge() {
        Instant now = clock.instant();
        for (Key key : history.keySet()) {
            history.computeIfPresent(key, (k, times) ->
                    times.isEmpty() || !times.peekLast().plus(k.action().totalWindow).isAfter(now) ? null : times);
        }
    }
}
