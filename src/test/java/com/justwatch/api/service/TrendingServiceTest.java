package com.justwatch.api.service;

import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoLikeRepository;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Trend listesi.
 *
 * Kritik nokta: beğeni sayısına göre sıralama SORGUDA yapılıyor, ancak
 * findAllById dönen satırların sırasını garanti etmez. Servis sırayı elle
 * geri kuruyor; aşağıdaki test bunu sabitler. Bu, gözle fark edilmesi zor
 * ama listenin anlamını tamamen bozan bir hata sınıfıdır.
 */
@ExtendWith(MockitoExtension.class)
class TrendingServiceTest {

    @Mock private VideoLikeRepository videoLikeRepository;
    @Mock private VideoRepository videoRepository;

    @InjectMocks private TrendingService trendingService;

    @Test
    @DisplayName("beğeni sırası korunur (findAllById'nin sırası değil)")
    void preservesLikeCountOrderNotDatabaseOrder() {
        when(videoLikeRepository.findTopVideoIdsByLikeCountSince(any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(3L, 1L, 2L));
        // DB kasıtlı olarak farklı sırada dönüyor.
        when(videoRepository.findAllById(List.of(3L, 1L, 2L)))
                .thenReturn(List.of(Fixtures.video(1L, "Bir"), Fixtures.video(2L, "Iki"), Fixtures.video(3L, "Uc")));

        List<Video> trending = trendingService.getTrending(3);

        assertThat(trending).extracting(Video::getId).containsExactly(3L, 1L, 2L);
    }

    @Test
    @DisplayName("posteri veya fragmanı olmayan video listeden elenir")
    void filtersOutUnpublishableVideos() {
        when(videoLikeRepository.findTopVideoIdsByLikeCountSince(any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(1L, 2L));
        when(videoRepository.findAllById(List.of(1L, 2L)))
                .thenReturn(List.of(Fixtures.video(1L, "Tam"), Fixtures.videoWithoutPoster(2L, "Postersiz")));
        // Liste limitin altında kaldığı için servis en yüksek puanlılarla tamamlar.
        when(videoRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        List<Video> trending = trendingService.getTrending(2);

        assertThat(trending).extracting(Video::getId).containsExactly(1L);
    }

    @Test
    @DisplayName("son 7 günde beğeni yoksa tüm zamanlara düşer")
    void fallsBackToAllTimeWhenNoRecentLikes() {
        when(videoLikeRepository.findTopVideoIdsByLikeCountSince(any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of());
        when(videoLikeRepository.findTopVideoIdsByLikeCount(any(Pageable.class)))
                .thenReturn(List.of(5L));
        when(videoRepository.findAllById(List.of(5L))).thenReturn(List.of(Fixtures.video(5L, "Klasik")));
        when(videoRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        assertThat(trendingService.getTrending(3)).extracting(Video::getId).containsExactly(5L);
    }

    @Test
    @DisplayName("hiç beğeni yoksa en yüksek puanlılara düşer")
    void fallsBackToTopRatedWhenNoLikesAtAll() {
        when(videoLikeRepository.findTopVideoIdsByLikeCountSince(any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of());
        when(videoLikeRepository.findTopVideoIdsByLikeCount(any(Pageable.class))).thenReturn(List.of());
        when(videoRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(Fixtures.video(9L, "En Yüksek Puan"))));

        assertThat(trendingService.getTrending(3)).extracting(Video::getId).containsExactly(9L);
    }

    @ParameterizedTest(name = "istenen={0} -> sorguya giden={1}")
    @CsvSource({"0, 10", "-5, 10", "7, 7", "999, 50"})
    @DisplayName("limit normalize edilir: geçersiz değer varsayılana, aşırı değer tavana çekilir")
    void normalizesRequestedLimit(int requested, int expected) {
        when(videoLikeRepository.findTopVideoIdsByLikeCountSince(any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of());
        when(videoLikeRepository.findTopVideoIdsByLikeCount(any(Pageable.class))).thenReturn(List.of());
        when(videoRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        trendingService.getTrending(requested);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(videoLikeRepository).findTopVideoIdsByLikeCountSince(any(Instant.class), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(expected);
    }
}
