package com.justwatch.api.service;

import com.justwatch.api.exception.TooManyRequestsException;
import com.justwatch.api.service.ActionThrottleService.Action;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ActionThrottleServiceTest {

    private final Clock clock = mock(Clock.class);
    private Instant now = Instant.parse("2026-12-13T10:00:00Z");
    private ActionThrottleService service;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenAnswer(i -> now);
        service = new ActionThrottleService(clock);
    }

    private void take(Action action, int times) {
        for (int i = 0; i < times; i++) service.take(action, 7L);
    }

    @Test
    @DisplayName("dakikada 5 yanıttan sonrası reddedilir, süre dolunca yeniden yazılır")
    void burstLimit() {
        take(Action.REPLY, 5);
        assertThatThrownBy(() -> service.take(Action.REPLY, 7L))
                .isInstanceOf(TooManyRequestsException.class).hasMessageContaining("Çok hızlı");

        now = now.plusSeconds(61);
        assertThatCode(() -> service.take(Action.REPLY, 7L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("bir kullanıcının ya da işlemin sınırı diğerini etkilemez")
    void limitsAreSeparate() {
        take(Action.REPLY, 5);
        assertThatCode(() -> service.take(Action.REPLY, 8L)).doesNotThrowAnyException();
        assertThatCode(() -> service.take(Action.REPORT, 7L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("yavaş ama sürekli şikâyet günlük sınıra takılır, ertesi gün açılır")
    void totalLimit() {
        for (int i = 0; i < 20; i++) {
            service.take(Action.REPORT, 7L);
            now = now.plus(Duration.ofMinutes(5));
        }
        assertThatThrownBy(() -> service.take(Action.REPORT, 7L)).isInstanceOf(TooManyRequestsException.class);

        now = now.plus(Duration.ofHours(24));
        assertThatCode(() -> service.take(Action.REPORT, 7L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("reddedilen istekler sayılmaz; temizlik süren sınırı silmez")
    void rejectedAttemptsDoNotExtendTheWait() {
        take(Action.REPLY, 5);
        for (int i = 0; i < 10; i++) assertThatThrownBy(() -> service.take(Action.REPLY, 7L));
        service.purge();
        assertThatThrownBy(() -> service.take(Action.REPLY, 7L));

        now = now.plusSeconds(61);
        assertThatCode(() -> take(Action.REPLY, 5)).doesNotThrowAnyException();
    }
}
