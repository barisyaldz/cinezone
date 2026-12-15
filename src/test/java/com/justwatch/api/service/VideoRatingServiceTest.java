package com.justwatch.api.service;

import com.justwatch.api.model.VideoRating;
import com.justwatch.api.repository.VideoRatingRepository;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Puanlama.
 *
 * Kritik nokta: rate() bir UPSERT'tir. Aynı kullanıcının aynı videoya ikinci
 * kez puan vermesi YENI SATIR AÇMAMALI, mevcut satırı güncellemeli. Aksi
 * halde ortalama puan sessizce bozulur (bir kullanıcı tek başına ortalamayı
 * istediği kadar aşağı/yukarı çekebilir). Aşağıdaki testler bunu sabitler.
 */
@ExtendWith(MockitoExtension.class)
class VideoRatingServiceTest {

    @Mock private VideoRatingRepository videoRatingRepository;
    @Mock private WatchGateService watchGateService;

    @InjectMocks private VideoRatingService videoRatingService;

    @Nested
    @DisplayName("rate()")
    class Rate {

        @Test
        @DisplayName("20 dk izlenmemiş film puanlanamaz")
        void ratingRequiresWatchTime() {
            doThrow(new com.justwatch.api.exception.ForbiddenException("20 dk"))
                    .when(watchGateService).requireInteraction(7L, 42L, "Puanlamak");

            assertThatThrownBy(() -> videoRatingService.rate(7L, 42L, 8)).hasMessageContaining("20 dk");
            verify(videoRatingRepository, never()).save(any());
        }

        @Test
        @DisplayName("ilk puan yeni kayıt olarak yazılır")
        void firstRatingCreatesNewRow() {
            when(videoRatingRepository.findByUserIdAndVideoId(7L, 42L)).thenReturn(Optional.empty());
            when(videoRatingRepository.save(any(VideoRating.class))).thenAnswer(inv -> inv.getArgument(0));

            videoRatingService.rate(7L, 42L, 9);

            ArgumentCaptor<VideoRating> saved = ArgumentCaptor.forClass(VideoRating.class);
            verify(videoRatingRepository).save(saved.capture());
            assertThat(saved.getValue().getUserId()).isEqualTo(7L);
            assertThat(saved.getValue().getVideoId()).isEqualTo(42L);
            assertThat(saved.getValue().getRating()).isEqualTo(9);
            assertThat(saved.getValue().getUpdatedAt()).isNotNull();
        }

        @Test
        @DisplayName("REGRESYON: aynı kullanıcı ikinci kez puanlayınca YENI satır açılmaz, mevcut satır güncellenir")
        void secondRatingUpdatesTheSameRowInsteadOfInserting() {
            VideoRating existing = Fixtures.rating(7L, 42L, 3);
            existing.setId(100L);
            when(videoRatingRepository.findByUserIdAndVideoId(7L, 42L)).thenReturn(Optional.of(existing));
            when(videoRatingRepository.save(any(VideoRating.class))).thenAnswer(inv -> inv.getArgument(0));

            videoRatingService.rate(7L, 42L, 10);

            ArgumentCaptor<VideoRating> saved = ArgumentCaptor.forClass(VideoRating.class);
            verify(videoRatingRepository).save(saved.capture());
            // Aynı entity: id korunuyor -> INSERT değil UPDATE.
            assertThat(saved.getValue()).isSameAs(existing);
            assertThat(saved.getValue().getId()).isEqualTo(100L);
            assertThat(saved.getValue().getRating()).isEqualTo(10);
        }

        @Test
        @DisplayName("güncellemede updatedAt tazelenir")
        void updateRefreshesTimestamp() {
            VideoRating existing = Fixtures.rating(7L, 42L, 3);
            var before = existing.getUpdatedAt();
            when(videoRatingRepository.findByUserIdAndVideoId(7L, 42L)).thenReturn(Optional.of(existing));
            when(videoRatingRepository.save(any(VideoRating.class))).thenAnswer(inv -> inv.getArgument(0));

            videoRatingService.rate(7L, 42L, 8);

            assertThat(existing.getUpdatedAt()).isAfter(before);
        }

        @ParameterizedTest(name = "{0} puanı kabul edilir")
        @ValueSource(ints = {1, 5, 10})
        @DisplayName("geçerli aralıktaki puanlar kabul edilir (sınırlar dahil)")
        void acceptsRatingsInRange(int value) {
            when(videoRatingRepository.findByUserIdAndVideoId(1L, 1L)).thenReturn(Optional.empty());
            when(videoRatingRepository.save(any(VideoRating.class))).thenAnswer(inv -> inv.getArgument(0));

            assertThat(videoRatingService.rate(1L, 1L, value).getRating()).isEqualTo(value);
        }

        @ParameterizedTest(name = "{0} puanı reddedilir")
        @ValueSource(ints = {0, -1, 11, 100})
        @DisplayName("aralık dışı puan reddedilir ve veritabanına HİÇ gidilmez")
        void rejectsRatingsOutOfRange(int value) {
            assertThatThrownBy(() -> videoRatingService.rate(1L, 1L, value))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("1 ile 10 arasında");

            verifyNoInteractions(videoRatingRepository);
        }

        @Test
        @DisplayName("eksik parametreler reddedilir ve veritabanına HİÇ gidilmez")
        void rejectsMissingParameters() {
            assertThatThrownBy(() -> videoRatingService.rate(null, 1L, 5)).isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> videoRatingService.rate(1L, null, 5)).isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> videoRatingService.rate(1L, 1L, null)).isInstanceOf(RuntimeException.class);

            verifyNoInteractions(videoRatingRepository);
        }
    }
}
