package com.justwatch.api.service;

import com.justwatch.api.model.VideoProgress;
import com.justwatch.api.repository.VideoProgressRepository;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * İzleme ilerlemesi ("izlemeye devam et").
 *
 * İki kritik nokta:
 *  1) saveProgress bir UPSERT'tir. Oynatıcı her birkaç saniyede bir konum
 *     gönderir; her çağrı yeni satır açsaydı tablo dakikalar içinde şişip
 *     "izlemeye devam et" listesi aynı filmi onlarca kez gösterirdi.
 *  2) Limitli okuma limiti SORGUYA geçirmeli; kullanıcının tüm ilerleme
 *     geçmişini belleğe alıp sonra kesmek ölçeği bozar.
 */
@ExtendWith(MockitoExtension.class)
class VideoProgressServiceTest {

    @Mock private VideoProgressRepository videoProgressRepository;

    @InjectMocks private VideoProgressService videoProgressService;

    @Nested
    @DisplayName("saveProgress()")
    class SaveProgress {

        @Test
        @DisplayName("ilk kayıt yeni satır olarak yazılır")
        void firstProgressCreatesNewRow() {
            when(videoProgressRepository.findByUserIdAndVideoId(7L, 42L)).thenReturn(Optional.empty());
            when(videoProgressRepository.save(any(VideoProgress.class))).thenAnswer(inv -> inv.getArgument(0));

            videoProgressService.saveProgress(7L, 42L, 120L, 7200L);

            ArgumentCaptor<VideoProgress> saved = ArgumentCaptor.forClass(VideoProgress.class);
            verify(videoProgressRepository).save(saved.capture());
            assertThat(saved.getValue().getUserId()).isEqualTo(7L);
            assertThat(saved.getValue().getVideoId()).isEqualTo(42L);
            assertThat(saved.getValue().getPositionSeconds()).isEqualTo(120L);
            assertThat(saved.getValue().getDurationSeconds()).isEqualTo(7200L);
            assertThat(saved.getValue().getUpdatedAt()).isNotNull();
        }

        @Test
        @DisplayName("REGRESYON: sonraki konum güncellemeleri YENI satır açmaz, mevcut satırı günceller")
        void subsequentUpdatesReuseTheSameRow() {
            VideoProgress existing = Fixtures.progress(7L, 42L, 120L);
            existing.setId(500L);
            when(videoProgressRepository.findByUserIdAndVideoId(7L, 42L)).thenReturn(Optional.of(existing));
            when(videoProgressRepository.save(any(VideoProgress.class))).thenAnswer(inv -> inv.getArgument(0));

            videoProgressService.saveProgress(7L, 42L, 300L, 7200L);

            ArgumentCaptor<VideoProgress> saved = ArgumentCaptor.forClass(VideoProgress.class);
            verify(videoProgressRepository).save(saved.capture());
            assertThat(saved.getValue()).isSameAs(existing);
            assertThat(saved.getValue().getId()).isEqualTo(500L);
            assertThat(saved.getValue().getPositionSeconds()).isEqualTo(300L);
        }

        @Test
        @DisplayName("süre bilinmiyorsa (null) kayıt yine de alınır, konum kaybolmaz")
        void durationIsOptional() {
            when(videoProgressRepository.findByUserIdAndVideoId(7L, 42L)).thenReturn(Optional.empty());
            when(videoProgressRepository.save(any(VideoProgress.class))).thenAnswer(inv -> inv.getArgument(0));

            VideoProgress result = videoProgressService.saveProgress(7L, 42L, 90L, null);

            assertThat(result.getPositionSeconds()).isEqualTo(90L);
            assertThat(result.getDurationSeconds()).isNull();
        }

        @Test
        @DisplayName("konum zorunludur; eksik parametreler veritabanına HİÇ gitmez")
        void rejectsMissingParameters() {
            assertThatThrownBy(() -> videoProgressService.saveProgress(null, 1L, 10L, 100L)).isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> videoProgressService.saveProgress(1L, null, 10L, 100L)).isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> videoProgressService.saveProgress(1L, 1L, null, 100L)).isInstanceOf(RuntimeException.class);

            verifyNoInteractions(videoProgressRepository);
        }
    }

    @Nested
    @DisplayName("getContinueWatching()")
    class ContinueWatching {

        @Test
        @DisplayName("limitsiz çağrı en son güncellenen başta döner")
        void unlimitedReturnsMostRecentFirst() {
            when(videoProgressRepository.findByUserIdOrderByUpdatedAtDesc(7L))
                    .thenReturn(List.of(Fixtures.progress(7L, 2L, 50L), Fixtures.progress(7L, 1L, 10L)));

            assertThat(videoProgressService.getContinueWatching(7L))
                    .extracting(VideoProgress::getVideoId)
                    .containsExactly(2L, 1L);
        }

        @Test
        @DisplayName("REGRESYON: limit SORGUYA geçirilir, tüm geçmiş belleğe alınıp kesilmez")
        void limitIsPushedIntoTheQuery() {
            when(videoProgressRepository.findByUserIdOrderByUpdatedAtDesc(eq(7L), any(Pageable.class)))
                    .thenReturn(List.of(Fixtures.progress(7L, 1L, 10L)));

            videoProgressService.getContinueWatching(7L, 5);

            ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
            verify(videoProgressRepository).findByUserIdOrderByUpdatedAtDesc(eq(7L), pageable.capture());
            assertThat(pageable.getValue().getPageNumber()).isZero();
            assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
            verify(videoProgressRepository, never()).findByUserIdOrderByUpdatedAtDesc(any());
        }

        @ParameterizedTest(name = "limit={0}")
        @ValueSource(ints = {0, -1, -100})
        @DisplayName("anlamsız limit için boş liste döner ve veritabanına HİÇ gidilmez")
        void nonPositiveLimitSkipsTheDatabase(int limit) {
            assertThat(videoProgressService.getContinueWatching(7L, limit)).isEmpty();

            verifyNoInteractions(videoProgressRepository);
        }

        @Test
        @DisplayName("kullanıcı id'siz istek reddedilir")
        void rejectsMissingUserId() {
            assertThatThrownBy(() -> videoProgressService.getContinueWatching(null)).isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> videoProgressService.getContinueWatching(null, 5)).isInstanceOf(RuntimeException.class);

            verifyNoInteractions(videoProgressRepository);
        }
    }

    @Test
    @DisplayName("ilerleme temizleme kullanıcı+video çiftine göre silinir")
    void clearProgressDeletesOnlyTheOwnPair() {
        videoProgressService.clearProgress(7L, 42L);

        verify(videoProgressRepository).deleteByUserIdAndVideoId(7L, 42L);
        verifyNoMoreInteractions(videoProgressRepository);
    }

    @Test
    @DisplayName("eksik id ile temizleme reddedilir")
    void clearProgressRejectsMissingIds() {
        assertThatThrownBy(() -> videoProgressService.clearProgress(null, 1L)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> videoProgressService.clearProgress(1L, null)).isInstanceOf(RuntimeException.class);

        verifyNoInteractions(videoProgressRepository);
    }
}
