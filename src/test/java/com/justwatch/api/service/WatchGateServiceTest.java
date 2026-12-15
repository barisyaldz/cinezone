package com.justwatch.api.service;

import com.justwatch.api.exception.ForbiddenException;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.VideoWatchTime;
import com.justwatch.api.repository.VideoCommentRepository;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.repository.VideoWatchTimeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;
import java.util.OptionalLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * "İzlemeden yorum/beğeni/puan yok" kuralları. Ölçü gerçek oynatma süresidir
 * (VideoWatchTime); ileri sarma bu sayıyı zaten artırmaz, burada yalnız eşikler denenir.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WatchGateServiceTest {

    @Mock private VideoRepository videoRepository;
    @Mock private VideoWatchTimeRepository watchTimeRepository;
    @Mock private VideoDurationService videoDurationService;
    @Mock private VideoCommentRepository videoCommentRepository;
    @InjectMocks private WatchGateService gate;

    private static final long USER = 7L;
    private static final long VIDEO = 42L;
    private final Video video = new Video();

    @BeforeEach
    void setUp() {
        video.setId(VIDEO);
        when(videoRepository.findById(VIDEO)).thenReturn(Optional.of(video));
    }

    private void given(long durationSeconds, long watchedSeconds) {
        when(videoDurationService.seconds(video)).thenReturn(
                durationSeconds > 0 ? OptionalLong.of(durationSeconds) : OptionalLong.empty());
        VideoWatchTime w = new VideoWatchTime(USER, VIDEO);
        w.setWatchedSeconds(watchedSeconds);
        when(watchTimeRepository.findByUserIdAndVideoId(USER, VIDEO)).thenReturn(Optional.of(w));
    }

    @Test
    @DisplayName("19 dk 59 sn izleyen yorum yapamaz; 20 dk izleyen yapabilir")
    void twentyMinutesExactly() {
        given(8178, 20 * 60 - 1);
        assertThatThrownBy(() -> gate.requireInteraction(USER, VIDEO, "Yorum yapmak"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Yorum yapmak için")
                .hasMessageContaining("20 dk")
                .hasMessageContaining("19 dk izledin");

        given(8178, 20 * 60);
        assertThatCode(() -> gate.requireInteraction(USER, VIDEO, "Yorum yapmak")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("hiç izlenmemiş film: kayıt yok = 0 sn")
    void neverWatched() {
        when(videoDurationService.seconds(video)).thenReturn(OptionalLong.of(6000));
        when(watchTimeRepository.findByUserIdAndVideoId(USER, VIDEO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> gate.requireInteraction(USER, VIDEO, "Beğenmek"))
                .hasMessageContaining("0 dk izledin");
    }

    @Test
    @DisplayName("20 dakikadan kısa filmde filmin tamamı yeterli")
    void shortFilmNeedsWholeFilm() {
        given(12 * 60, 12 * 60);
        assertThatCode(() -> gate.requireInteraction(USER, VIDEO, "Puanlamak")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Mutlaka İzlemelisin: filmin %75'i gerekir (yukarı yuvarlanır)")
    void mustWatchNeedsSeventyFivePercent() {
        given(8178, 6133); // 8178 * 0.75 = 6133.5 → 6134
        assertThatThrownBy(() -> gate.requireMustWatch(USER, VIDEO))
                .hasMessageContaining("%75");

        given(8178, 6134);
        assertThatCode(() -> gate.requireMustWatch(USER, VIDEO)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("süresi bilinmeyen film Mutlaka İzlemelisin'e eklenemez")
    void mustWatchNeedsKnownDuration() {
        given(0, 99_999);
        assertThatThrownBy(() -> gate.requireMustWatch(USER, VIDEO))
                .hasMessageContaining("süresi bilinmediği");
    }

    @Test
    @DisplayName("durum: düğmeler ve yorum sayısı tek yanıtta")
    void statusSummarisesEverything() {
        given(8178, 30 * 60);
        when(videoCommentRepository.countByUserIdAndVideoIdAndParentIdIsNull(USER, VIDEO)).thenReturn(1L);

        WatchGateService.Status s = gate.status(USER, VIDEO);

        assertThat(s.canInteract()).isTrue();
        assertThat(s.canMustWatch()).isFalse();
        assertThat(s.interactRequiredSeconds()).isEqualTo(1200);
        assertThat(s.mustWatchRequiredSeconds()).isEqualTo(6134);
        assertThat(s.myCommentCount()).isEqualTo(1);
        assertThat(s.maxComments()).isEqualTo(2);
    }

    @Test
    void minutesLabel() {
        assertThat(WatchGateService.minutes(59)).isEqualTo("0 dk");
        assertThat(WatchGateService.minutes(20 * 60)).isEqualTo("20 dk");
        assertThat(WatchGateService.minutes(6134)).isEqualTo("1 sa 42 dk");
    }
}
