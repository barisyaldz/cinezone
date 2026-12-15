package com.justwatch.api.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Açık sayfalara anlık haber veren kanal (Server-Sent Events): yeni mesaj, okundu, yazıyor, bildirim.
 *
 * Kanaldan yalnız "şu kullanıcıyla sohbet değişti" işareti geçer, mesaj metni geçmez; sayfa veriyi
 * normal uçlardan çeker. Böylece bağlantı açıkken banlanan biri kanaldan içerik okuyamaz.
 * Bağlantılar bellekte tutulur: tek sunucu için yeterli.
 */
@Service
public class LiveUpdateService {

    private static final Logger log = LoggerFactory.getLogger(LiveUpdateService.class);

    /** Süre dolunca tarayıcı yeniden bağlanır ve oturumu yeniden doğrulanır. */
    private static final long TIMEOUT_MS = 30 * 60_000L;
    static final int MAX_CONNECTIONS_PER_USER = 10;

    private final Map<Long, List<SseEmitter>> connections = new ConcurrentHashMap<>();
    private final Executor executor;

    public LiveUpdateService() {
        // Yavaş bir istemci diğerlerini bekletmesin: her gönderim kendi sanal iş parçacığında.
        this(Executors.newVirtualThreadPerTaskExecutor());
    }

    LiveUpdateService(Executor executor) {
        this.executor = executor;
    }

    public SseEmitter connect(Long userId) {
        SseEmitter emitter = newEmitter();
        emitter.onCompletion(() -> remove(userId, emitter));
        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> remove(userId, emitter));

        List<SseEmitter> dropped = new ArrayList<>();
        connections.compute(userId, (k, list) -> {
            List<SseEmitter> next = list == null ? new ArrayList<>() : new ArrayList<>(list);
            while (next.size() >= MAX_CONNECTIONS_PER_USER) dropped.add(next.remove(0));
            next.add(emitter);
            return List.copyOf(next);
        });
        dropped.forEach(SseEmitter::complete);
        deliver(userId, emitter, SseEmitter.event().name("ready").data("{}"));
        return emitter;
    }

    SseEmitter newEmitter() {
        return new SseEmitter(TIMEOUT_MS);
    }

    /**
     * @param aboutUserId olayın ilgili olduğu diğer kullanıcı (sohbetin karşı tarafı); yoksa null
     */
    public void publish(Long toUserId, String type, Long aboutUserId) {
        if (!connections.containsKey(toUserId)) return;
        Runnable send = () -> executor.execute(() -> {
            for (SseEmitter e : connections.getOrDefault(toUserId, List.of())) {
                deliver(toUserId, e, SseEmitter.event().name(type)
                        .data("{\"userId\":" + aboutUserId + "}"));
            }
        });
        // Haber, kayıt veritabanına işlendikten sonra gitmeli; yoksa sayfa eski veriyi çeker.
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }

    /** Kullanıcının açık kanallarını kapatır (oturumları geçersiz kılınınca). Yeniden bağlanırken kimlik sorulur. */
    public void disconnect(Long userId) {
        List<SseEmitter> open = connections.remove(userId);
        if (open != null) open.forEach(SseEmitter::complete);
    }

    /** Aradaki proxy'ler sessiz bağlantıyı kapatmasın; kopmuş bağlantılar da böyle ayıklanır. */
    @Scheduled(fixedDelay = 25_000)
    public void heartbeat() {
        connections.forEach((userId, list) -> list.forEach(e ->
                executor.execute(() -> deliver(userId, e, SseEmitter.event().comment("canli")))));
    }

    int connectionCount(Long userId) {
        return connections.getOrDefault(userId, List.of()).size();
    }

    private void deliver(Long userId, SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (Exception e) {
            // Sekme kapanmış: olağan durum.
            log.debug("Canlı bağlantı koptu (kullanıcı {}): {}", userId, e.getMessage());
            remove(userId, emitter);
        }
    }

    private void remove(Long userId, SseEmitter emitter) {
        connections.computeIfPresent(userId, (k, list) -> {
            List<SseEmitter> next = list.stream().filter(e -> e != emitter).toList();
            return next.isEmpty() ? null : next;
        });
    }
}
