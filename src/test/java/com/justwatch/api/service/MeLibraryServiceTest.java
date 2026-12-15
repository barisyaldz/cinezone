package com.justwatch.api.service;

import com.justwatch.api.model.WatchHistory;
import com.justwatch.api.repository.*;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Kütüphane özeti (/api/me/library).
 *
 * Bu uç beş ayrı tabloyu okuyor. Önceden her birinin kullanıcıya ait TÜM
 * satırlarını çekip Java tarafında ilk 20'ye kırpıyordu; çok izleyen bir
 * kullanıcıda bu binlerce satır demekti. Limit artık sorgunun içinde.
 * Aşağıdaki testler limitin DB'ye gittiğini sabitler.
 */
@ExtendWith(MockitoExtension.class)
class MeLibraryServiceTest {

    @Mock private WatchlistRepository watchlistRepository;
    @Mock private VideoLikeRepository videoLikeRepository;
    @Mock private VideoRatingRepository videoRatingRepository;
    @Mock private VideoProgressRepository videoProgressRepository;
    @Mock private WatchHistoryRepository watchHistoryRepository;
    @Mock private VideoRepository videoRepository;

    @InjectMocks private MeLibraryService meLibraryService;

    private static final long USER_ID = 7L;
    private static final int EXPECTED_LIMIT = 20;

    @BeforeEach
    void stubWatchHistoryPage() {
        // Page dönen tek çağrı; Mockito varsayılanı null olduğu için açıkça veriyoruz.
        lenient().when(watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(anyLong(), any(Pageable.class)))
                .thenReturn(new PageImpl<WatchHistory>(List.of()));
    }

    @Test
    @DisplayName("REGRESYON: beş bölümün hepsinde limit sorguya geçirilir")
    void everySectionPushesItsLimitIntoTheQuery() {
        meLibraryService.getLibrary(USER_ID);

        assertThat(pageSizeOf(captureWatchlistPageable())).isEqualTo(EXPECTED_LIMIT);
        assertThat(pageSizeOf(captureLikesPageable())).isEqualTo(EXPECTED_LIMIT);
        assertThat(pageSizeOf(captureRatingsPageable())).isEqualTo(EXPECTED_LIMIT);
        assertThat(pageSizeOf(captureProgressPageable())).isEqualTo(EXPECTED_LIMIT);
        assertThat(pageSizeOf(captureHistoryPageable())).isEqualTo(EXPECTED_LIMIT);
    }

    @Test
    @DisplayName("REGRESYON: limitsiz finder'lar çağrılmaz")
    void neverCallsUnboundedFinders() {
        meLibraryService.getLibrary(USER_ID);

        verify(watchlistRepository, never()).findByUserIdOrderByCreatedAtDesc(anyLong());
        verify(videoProgressRepository, never()).findByUserIdOrderByUpdatedAtDesc(anyLong());
        verify(watchHistoryRepository, never()).findByUserIdOrderByWatchedAtDesc(anyLong());
    }

    @Test
    @DisplayName("REGRESYON: beğeniler için tam satır değil sadece videoId kolonu çekilir")
    void likesFetchOnlyTheVideoIdColumn() {
        meLibraryService.getLibrary(USER_ID);

        verify(videoLikeRepository).findVideoIdsByUserId(eq(USER_ID), any(Pageable.class));
    }

    @Test
    @DisplayName("izleme geçmişinde silinmiş video atlanır, uç patlamaz")
    void skipsDeletedVideosInHistory() {
        when(watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(anyLong(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(
                        Fixtures.watchHistory(USER_ID, 1L),
                        Fixtures.watchHistory(USER_ID, 404L))));
        when(videoRepository.findAllById(any())).thenReturn(List.of(Fixtures.video(1L, "Var")));

        var library = meLibraryService.getLibrary(USER_ID);

        assertThat(library.getWatchHistory()).hasSize(1);
    }

    // ------------------------------------------------------------- yardımcılar

    private static int pageSizeOf(Pageable pageable) {
        return pageable.getPageSize();
    }

    private Pageable captureWatchlistPageable() {
        ArgumentCaptor<Pageable> c = ArgumentCaptor.forClass(Pageable.class);
        verify(watchlistRepository).findByUserIdOrderByCreatedAtDesc(eq(USER_ID), c.capture());
        return c.getValue();
    }

    private Pageable captureLikesPageable() {
        ArgumentCaptor<Pageable> c = ArgumentCaptor.forClass(Pageable.class);
        verify(videoLikeRepository).findVideoIdsByUserId(eq(USER_ID), c.capture());
        return c.getValue();
    }

    private Pageable captureRatingsPageable() {
        ArgumentCaptor<Pageable> c = ArgumentCaptor.forClass(Pageable.class);
        verify(videoRatingRepository).findByUserIdOrderByUpdatedAtDesc(eq(USER_ID), c.capture());
        return c.getValue();
    }

    private Pageable captureProgressPageable() {
        ArgumentCaptor<Pageable> c = ArgumentCaptor.forClass(Pageable.class);
        verify(videoProgressRepository).findByUserIdOrderByUpdatedAtDesc(eq(USER_ID), c.capture());
        return c.getValue();
    }

    private Pageable captureHistoryPageable() {
        ArgumentCaptor<Pageable> c = ArgumentCaptor.forClass(Pageable.class);
        verify(watchHistoryRepository).findByUserIdOrderByWatchedAtDesc(eq(USER_ID), c.capture());
        return c.getValue();
    }
}
