package com.justwatch.api.service;

import com.justwatch.api.dto.VideoDetailResponseDto;
import com.justwatch.api.model.Video;
import com.justwatch.api.repository.*;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Film detay sayfası.
 *
 * Kritik nokta: bu uç HEM anonim HEM girişli kullanıcıya açık. Kullanıcı
 * çözülemediği anda "benim durumum" (beğendim mi, listemde mi, kaldığım yer)
 * bölümü null kalmalı; uç patlamamalı. Anonim ziyaretçiye 500 döndüren bir
 * detay sayfası, sitenin en çok görüntülenen ekranını komple kaybettirir.
 *
 * İkinci nokta: eksik görsel/fragman alanları için YARIM URL üretilmemeli
 * ("https://image.tmdb.org/t/p/w500null" gibi kırık adresler).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class VideoDetailServiceTest {

    @Mock private CurrentUserService currentUserService;
    @Mock private VideoRepository videoRepository;
    @Mock private VideoLikeRepository videoLikeRepository;
    @Mock private WatchlistRepository watchlistRepository;
    @Mock private VideoRatingRepository videoRatingRepository;
    @Mock private VideoProgressRepository videoProgressRepository;
    @Mock private VideoCommentRepository videoCommentRepository;
    @Mock private VideoRecommendationService videoRecommendationService;

    @InjectMocks private VideoDetailService videoDetailService;

    @BeforeEach
    void setUpDefaults() {
        when(videoLikeRepository.countByVideoId(anyLong())).thenReturn(0L);
        when(videoRatingRepository.countByVideoId(anyLong())).thenReturn(0L);
        when(videoRatingRepository.findAverageRatingByVideoId(anyLong())).thenReturn(Optional.empty());
        when(videoCommentRepository.countByVideoId(anyLong())).thenReturn(0L);
        when(videoRecommendationService.recommendSimilar(anyLong(), anyInt())).thenReturn(List.of());
        when(videoLikeRepository.existsByUserIdAndVideoId(anyLong(), anyLong())).thenReturn(false);
        when(watchlistRepository.existsByUserIdAndVideoId(anyLong(), anyLong())).thenReturn(false);
        when(videoRatingRepository.findByUserIdAndVideoId(anyLong(), anyLong())).thenReturn(Optional.empty());
        when(videoProgressRepository.findByUserIdAndVideoId(anyLong(), anyLong())).thenReturn(Optional.empty());
    }

    private void videoExists(Video video) {
        when(videoRepository.findById(video.getId())).thenReturn(Optional.of(video));
    }

    @Nested
    @DisplayName("giriş kontrolleri")
    class Guards {

        @Test
        @DisplayName("id'siz istek reddedilir ve veritabanına gidilmez")
        void rejectsMissingId() {
            assertThatThrownBy(() -> videoDetailService.getDetail(null))
                    .isInstanceOf(RuntimeException.class);

            verify(videoRepository, never()).findById(any());
        }

        @Test
        @DisplayName("var olmayan film için hata fırlatılır")
        void unknownVideoThrows() {
            when(videoRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> videoDetailService.getDetail(404L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("bulunamadı");
        }
    }

    @Nested
    @DisplayName("kullanıcı durumu (myState)")
    class MyState {

        @Test
        @DisplayName("anonim ziyaretçide myState null kalır, uç PATLAMAZ")
        void anonymousVisitorGetsNullMyState() {
            videoExists(Fixtures.video(42L, "Matrix"));
            when(currentUserService.getCurrentUserId()).thenThrow(new RuntimeException("not authenticated"));

            VideoDetailResponseDto detail = videoDetailService.getDetail(42L);

            assertThat(detail.getMyState()).isNull();
            assertThat(detail.getVideo().getTitle()).isEqualTo("Matrix");
        }

        @Test
        @DisplayName("kullanıcı id'si null dönerse de myState null kalır")
        void nullUserIdAlsoYieldsNullMyState() {
            videoExists(Fixtures.video(42L, "Matrix"));
            when(currentUserService.getCurrentUserId()).thenReturn(null);

            assertThat(videoDetailService.getDetail(42L).getMyState()).isNull();
        }

        @Test
        @DisplayName("anonim ziyaretçide kişiye özel sorgular HİÇ atılmaz")
        void anonymousVisitorSkipsPersonalQueries() {
            videoExists(Fixtures.video(42L, "Matrix"));
            when(currentUserService.getCurrentUserId()).thenThrow(new RuntimeException("not authenticated"));

            videoDetailService.getDetail(42L);

            verify(videoLikeRepository, never()).existsByUserIdAndVideoId(anyLong(), anyLong());
            verify(watchlistRepository, never()).existsByUserIdAndVideoId(anyLong(), anyLong());
            verify(videoRatingRepository, never()).findByUserIdAndVideoId(anyLong(), anyLong());
            verify(videoProgressRepository, never()).findByUserIdAndVideoId(anyLong(), anyLong());
        }

        @Test
        @DisplayName("girişli kullanıcının beğeni/liste/puan/ilerleme durumu doldurulur")
        void loggedInUserStateIsPopulated() {
            videoExists(Fixtures.video(42L, "Matrix"));
            when(currentUserService.getCurrentUserId()).thenReturn(7L);
            when(videoLikeRepository.existsByUserIdAndVideoId(7L, 42L)).thenReturn(true);
            when(watchlistRepository.existsByUserIdAndVideoId(7L, 42L)).thenReturn(true);
            when(videoRatingRepository.findByUserIdAndVideoId(7L, 42L))
                    .thenReturn(Optional.of(Fixtures.rating(7L, 42L, 9)));
            when(videoProgressRepository.findByUserIdAndVideoId(7L, 42L))
                    .thenReturn(Optional.of(Fixtures.progress(7L, 42L, 615L)));

            VideoDetailResponseDto.MyStateDto state = videoDetailService.getDetail(42L).getMyState();

            assertThat(state).isNotNull();
            assertThat(state.isLiked()).isTrue();
            assertThat(state.isInWatchlist()).isTrue();
            assertThat(state.getMyRating()).isEqualTo(9);
            assertThat(state.getProgress().getPositionSeconds()).isEqualTo(615L);
        }

        @Test
        @DisplayName("hiç izlenmemiş filmde ilerleme null kalır, sıfır uydurulmaz")
        void noProgressStaysNull() {
            videoExists(Fixtures.video(42L, "Matrix"));
            when(currentUserService.getCurrentUserId()).thenReturn(7L);

            VideoDetailResponseDto.MyStateDto state = videoDetailService.getDetail(42L).getMyState();

            assertThat(state.getProgress()).isNull();
            assertThat(state.getMyRating()).isNull();
        }
    }

    @Nested
    @DisplayName("istatistikler")
    class Stats {

        @Test
        @DisplayName("hiç puan yoksa ortalama null kalır (0.0 diye gösterilmez)")
        void averageStaysNullWhenNobodyRated() {
            videoExists(Fixtures.video(42L, "Matrix"));
            when(currentUserService.getCurrentUserId()).thenReturn(null);

            assertThat(videoDetailService.getDetail(42L).getStats().getAvgRating()).isNull();
        }

        @Test
        @DisplayName("REGRESYON: sayımlar DB'de yapılır, yorum/beğeni satırları belleğe alınmaz")
        void countsAreDoneInTheDatabase() {
            videoExists(Fixtures.video(42L, "Matrix"));
            when(currentUserService.getCurrentUserId()).thenReturn(null);
            when(videoLikeRepository.countByVideoId(42L)).thenReturn(31L);
            when(videoRatingRepository.countByVideoId(42L)).thenReturn(12L);
            when(videoCommentRepository.countByVideoId(42L)).thenReturn(5L);
            when(videoRatingRepository.findAverageRatingByVideoId(42L)).thenReturn(Optional.of(8.25d));

            VideoDetailResponseDto.StatsDto stats = videoDetailService.getDetail(42L).getStats();

            assertThat(stats.getLikeCount()).isEqualTo(31L);
            assertThat(stats.getRatingCount()).isEqualTo(12L);
            assertThat(stats.getCommentCount()).isEqualTo(5L);
            assertThat(stats.getAvgRating()).isEqualTo(8.25d);
            verify(videoCommentRepository, never()).findAll();
        }
    }

    @Nested
    @DisplayName("adres üretimi")
    class UrlBuilding {

        @Test
        @DisplayName("dolu alanlar tam adrese çevrilir")
        void presentPathsBecomeFullUrls() {
            Video v = Fixtures.video(42L, "Matrix");
            v.setBackdropPath("/backdrop42.jpg");
            videoExists(v);
            when(currentUserService.getCurrentUserId()).thenReturn(null);

            VideoDetailResponseDto.VideoDto dto = videoDetailService.getDetail(42L).getVideo();

            assertThat(dto.getPosterUrl()).isEqualTo("https://image.tmdb.org/t/p/w500/poster42.jpg");
            assertThat(dto.getBackdropUrl()).isEqualTo("https://image.tmdb.org/t/p/w1280/backdrop42.jpg");
            assertThat(dto.getPlayUrl()).isEqualTo("https://www.youtube.com/embed/trailer42");
        }

        @Test
        @DisplayName("eksik alanlarda KIRIK adres üretilmez, null kalır")
        void missingPathsProduceNullInsteadOfBrokenUrls() {
            Video v = Fixtures.video(42L, "Matrix");
            v.setPosterPath(null);
            v.setBackdropPath("   ");
            v.setYoutubeTrailerId("");
            videoExists(v);
            when(currentUserService.getCurrentUserId()).thenReturn(null);

            VideoDetailResponseDto.VideoDto dto = videoDetailService.getDetail(42L).getVideo();

            assertThat(dto.getPosterUrl()).isNull();
            assertThat(dto.getBackdropUrl()).isNull();
            assertThat(dto.getPlayUrl()).isNull();
        }
    }

    @Nested
    @DisplayName("benzer filmler")
    class Similar {

        @Test
        @DisplayName("öneri listesi kart olarak döner")
        void recommendationsAreMappedToCards() {
            videoExists(Fixtures.video(42L, "Matrix"));
            when(currentUserService.getCurrentUserId()).thenReturn(null);
            when(videoRecommendationService.recommendSimilar(eq(42L), anyInt()))
                    .thenReturn(List.of(Fixtures.video(1L, "Inception"), Fixtures.video(2L, "Tenet")));

            assertThat(videoDetailService.getDetail(42L).getSimilar())
                    .extracting(VideoDetailResponseDto.VideoCardDto::getTitle)
                    .containsExactly("Inception", "Tenet");
        }

        @Test
        @DisplayName("öneri listesindeki null kayıt elenir, uç patlamaz")
        void nullRecommendationsAreFilteredOut() {
            videoExists(Fixtures.video(42L, "Matrix"));
            when(currentUserService.getCurrentUserId()).thenReturn(null);
            List<Video> withNull = new ArrayList<>();
            withNull.add(Fixtures.video(1L, "Inception"));
            withNull.add(null);
            when(videoRecommendationService.recommendSimilar(eq(42L), anyInt())).thenReturn(withNull);

            assertThat(videoDetailService.getDetail(42L).getSimilar()).hasSize(1);
        }

        @Test
        @DisplayName("benzer film yoksa boş liste döner, null dönmez")
        void emptyRecommendationsYieldEmptyList() {
            videoExists(Fixtures.video(42L, "Matrix"));
            when(currentUserService.getCurrentUserId()).thenReturn(null);

            assertThat(videoDetailService.getDetail(42L).getSimilar()).isEmpty();
        }
    }
}
