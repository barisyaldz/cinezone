package com.justwatch.api.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LiveUpdateServiceTest {

    private final List<RecordingEmitter> emitters = new ArrayList<>();
    private final LiveUpdateService service = new LiveUpdateService(Runnable::run) {
        @Override
        SseEmitter newEmitter() {
            RecordingEmitter e = new RecordingEmitter();
            emitters.add(e);
            return e;
        }
    };

    private static class RecordingEmitter extends SseEmitter {
        final List<String> sent = new ArrayList<>();
        boolean broken;
        boolean completed;

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            if (broken) throw new IOException("bağlantı koptu");
            StringBuilder text = new StringBuilder();
            builder.build().forEach(d -> text.append(d.getData()));
            sent.add(text.toString());
        }

        @Override
        public synchronized void complete() {
            completed = true;
        }
    }

    @Test
    @DisplayName("olay yalnız ilgili kullanıcının bütün açık sekmelerine gider")
    void eventsReachOnlyTheirUser() {
        service.connect(7L);
        service.connect(7L);
        service.connect(99L);

        service.publish(7L, "message", 99L);

        assertThat(emitters.get(0).sent).last().asString().contains("event:message", "{\"userId\":99}");
        assertThat(emitters.get(1).sent).hasSize(2);
        assertThat(emitters.get(2).sent).hasSize(1); // yalnız "ready"
    }

    @Test
    @DisplayName("işlem sürerken yapılan yayın, kayıt tamamlanana kadar bekler")
    void publishWaitsForCommit() {
        service.connect(7L);
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.publish(7L, "message", 99L);
            assertThat(emitters.get(0).sent).hasSize(1);

            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            assertThat(emitters.get(0).sent).hasSize(2);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("kopmuş bağlantı ayıklanır, diğer sekme haber almaya devam eder")
    void brokenConnectionsAreRemoved() {
        service.connect(7L);
        service.connect(7L);
        emitters.get(0).broken = true;

        service.heartbeat();

        assertThat(service.connectionCount(7L)).isEqualTo(1);
        service.publish(7L, "read", 99L);
        assertThat(emitters.get(1).sent).last().asString().contains("event:read");
    }

    @Test
    @DisplayName("bir kullanıcı sınırsız bağlantı açamaz: en eskisi kapatılır")
    void connectionsPerUserAreLimited() {
        for (int i = 0; i <= LiveUpdateService.MAX_CONNECTIONS_PER_USER; i++) service.connect(7L);

        assertThat(service.connectionCount(7L)).isEqualTo(LiveUpdateService.MAX_CONNECTIONS_PER_USER);
        assertThat(emitters.get(0).completed).isTrue();
    }
}
