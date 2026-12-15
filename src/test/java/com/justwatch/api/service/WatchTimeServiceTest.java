package com.justwatch.api.service;

import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.VideoWatchTime;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.repository.VideoWatchTimeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Gerçek izleme süresi sayacı. Repository küçük bir bellek içi sahte ile taklit edilir
 * ki "son kredi zamanı" ardışık çağrılar arasında gerçekten taşınsın.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WatchTimeServiceTest {

    private static final Instant T0 = Instant.parse("2026-10-06T20:00:00Z");
    private static final long USER = 7L;
    private static final long MATRIX = 1L;
    private static final long OTHER_FILM = 2L;

    @Mock private VideoWatchTimeRepository repo;
    @Mock private VideoRepository videoRepository;
    @Mock private VideoDurationService videoDurationService;
    @Mock private TransactionTemplate tx;

    private final Map<Long, VideoWatchTime> rows = new HashMap<>();
    private Instant now = T0;

    private WatchTimeService service() {
        Clock clock = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return now; }
        };
        return new WatchTimeService(repo, videoRepository, videoDurationService, tx, clock);
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void fakeRepository() {
        when(tx.execute(any())).thenAnswer(inv -> ((TransactionCallback<Object>) inv.getArgument(0))
                .doInTransaction(mock(TransactionStatus.class)));
        when(videoRepository.findById(anyLong())).thenAnswer(inv -> {
            Video v = new Video();
            v.setId(inv.getArgument(0));
            return Optional.of(v);
        });
        // Varsayılan: film 100 dk.
        when(videoDurationService.seconds(any())).thenReturn(OptionalLong.of(100 * 60));
        when(repo.findByUserIdAndVideoId(eq(USER), anyLong()))
                .thenAnswer(inv -> Optional.ofNullable(rows.get(inv.<Long>getArgument(1))));
        when(repo.findLastCreditAt(USER)).thenAnswer(inv -> rows.values().stream()
                .map(VideoWatchTime::getUpdatedAt).max(Instant::compareTo));
        when(repo.save(any())).thenAnswer(inv -> {
            VideoWatchTime w = inv.getArgument(0);
            rows.put(w.getVideoId(), w);
            return w;
        });
    }

    private void after(long seconds) {
        now = now.plusSeconds(seconds);
    }

    @Test
    @DisplayName("normal izleme: 15 sn'de bir bildirilen süre aynen eklenir")
    void normalPlaybackIsCreditedFully() {
        WatchTimeService s = service();
        s.credit(USER, MATRIX, 15);
        after(15);
        s.credit(USER, MATRIX, 15);
        after(15);

        assertThat(s.credit(USER, MATRIX, 15).totalSeconds()).isEqualTo(45);
    }

    @Test
    @DisplayName("sahte büyük istek: tek istekte en fazla 60 sn yazılır")
    void singleBeatIsCapped() {
        assertThat(service().credit(USER, MATRIX, 5 * 3600).credited())
                .isEqualTo(WatchTimeService.MAX_SECONDS_PER_BEAT);
    }

    @Test
    @DisplayName("art arda sahte istekler: geçen gerçek süreden fazlası yazılamaz")
    void cannotCreditMoreThanElapsedWallClock() {
        WatchTimeService s = service();
        s.credit(USER, MATRIX, 15);
        after(2);

        // 2 sn sonra yine "15 sn izledim" denirse yalnızca 2 sn (+1 sn pay) yazılır.
        assertThat(s.credit(USER, MATRIX, 15).credited()).isEqualTo(3);
    }

    @Test
    @DisplayName("iki sekmede iki film aynı anda: toplam süre ikiye katlanmaz")
    void parallelTabsDoNotDoubleCount() {
        WatchTimeService s = service();
        s.credit(USER, MATRIX, 15);
        after(15);
        long a = s.credit(USER, MATRIX, 15).credited();
        long b = s.credit(USER, OTHER_FILM, 15).credited();

        assertThat(a).isEqualTo(15);
        assertThat(b).isLessThanOrEqualTo(WatchTimeService.TOLERANCE_SECONDS);
    }

    @Test
    @DisplayName("uzun aradan sonra (duraklatma) gelen istek yalnızca bildirdiği kadar yazar")
    void afterPauseOnlyClaimedSecondsCount() {
        WatchTimeService s = service();
        s.credit(USER, MATRIX, 15);
        after(3600);

        assertThat(s.credit(USER, MATRIX, 10).credited()).isEqualTo(10);
    }

    @Test
    @DisplayName("olmayan video için süre yazılmaz")
    void unknownVideoIsRejected() {
        when(videoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().credit(USER, 99L, 15)).isInstanceOf(NotFoundException.class);
        verify(repo, never()).save(any());
    }

    /** 100 dk'lık filmi gerçek zamanda baştan sona izlemiş gibi kalp atışları gönderir. */
    private long watchFor(WatchTimeService s, long filmId, long seconds) {
        long credited = 0;
        for (long t = 0; t < seconds; t += 15) {
            credited += s.credit(USER, filmId, 15).credited();
            after(15);
        }
        return credited;
    }

    @Test
    @DisplayName("100 dk'lık film: tekrar izlense de en fazla 100 dk kazanılır")
    void rewatchingDoesNotExceedFilmDuration() {
        WatchTimeService s = service();
        watchFor(s, MATRIX, 100 * 60);
        long second = watchFor(s, MATRIX, 30 * 60);

        assertThat(second).isZero();
        assertThat(s.credit(USER, MATRIX, 15).totalSeconds()).isEqualTo(100 * 60);
    }

    @Test
    @DisplayName("filmi yarıda bırakıp sonra devam edince kalan süre kazanılmaya devam eder")
    void resumingLaterKeepsEarningUntilDuration() {
        WatchTimeService s = service();
        watchFor(s, MATRIX, 40 * 60);
        after(24 * 3600); // ertesi gün devam
        long rest = watchFor(s, MATRIX, 90 * 60);

        assertThat(rest).isEqualTo(60 * 60);
        WatchTimeService.Credit status = s.status(USER, MATRIX);
        assertThat(status.totalSeconds()).isEqualTo(100 * 60);
        assertThat(status.durationSeconds()).isEqualTo(100 * 60);
    }

    @Test
    @DisplayName("süresi bilinmeyen filmde yalnızca duvar saati sınırı uygulanır")
    void unknownDurationFallsBackToWallClockOnly() {
        when(videoDurationService.seconds(any())).thenReturn(OptionalLong.empty());

        WatchTimeService.Credit c = service().credit(USER, MATRIX, 15);

        assertThat(c.credited()).isEqualTo(15);
        assertThat(c.durationSeconds()).isNull();
    }
}
