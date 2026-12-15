package com.justwatch.api.service;

import com.justwatch.api.dto.UserStatsDto;
import com.justwatch.api.repository.VideoProgressRepository;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.repository.VideoWatchTimeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Kullanıcı istatistikleri.
 *
 * Performans regresyonu da burada korunuyor: bu uç daha önce kullanıcının TÜM
 * ilerleme satırlarını ve o videoların tam entity'lerini (açıklama, poster,
 * backdrop dahil) sadece toplam süre ve tür sayımı için belleğe alıyordu.
 */
@ExtendWith(MockitoExtension.class)
class UserStatsServiceTest {

    @Mock private VideoProgressRepository videoProgressRepository;
    @Mock private VideoWatchTimeRepository videoWatchTimeRepository;
    @Mock private VideoRepository videoRepository;

    @InjectMocks private UserStatsService userStatsService;

    private static final long USER_ID = 7L;

    @Test
    @DisplayName("gerçek izleme süresi saniyeden dakikaya çevrilir; film sayısı gerçek izlemeden gelir")
    void convertsSecondsToMinutes() {
        when(videoWatchTimeRepository.sumWatchedSeconds(USER_ID)).thenReturn(7_320L);
        when(videoWatchTimeRepository.countWatchedFilms(USER_ID)).thenReturn(3L);

        UserStatsDto stats = userStatsService.getStats(USER_ID);

        assertThat(stats.getTotalWatchTimeMinutes()).isEqualTo(122);
        assertThat(stats.getTotalFilmsWatched()).isEqualTo(3);
    }

    @Test
    @DisplayName("virgüllü tür alanı parçalanır ve en çok geçen tür seçilir")
    void picksMostFrequentGenreFromCommaSeparatedField() {
        when(videoProgressRepository.findDistinctVideoIdsByUserId(USER_ID)).thenReturn(List.of(1L, 2L, 3L));
        when(videoRepository.findGenresByIdIn(List.of(1L, 2L, 3L)))
                .thenReturn(List.of("Action, Drama", "Action", "Comedy"));

        assertThat(userStatsService.getStats(USER_ID).getFavoriteGenre()).isEqualTo("Action");
    }

    @Test
    @DisplayName("hiç ilerleme yoksa tür sorgusu hiç atılmaz")
    void skipsGenreQueryWhenNoProgress() {
        when(videoProgressRepository.findDistinctVideoIdsByUserId(USER_ID)).thenReturn(List.of());

        assertThat(userStatsService.getStats(USER_ID).getFavoriteGenre()).isNull();
        verify(videoRepository, never()).findGenresByIdIn(any());
    }

    @Test
    @DisplayName("REGRESYON: ilerleme satırları ve video entity'leri belleğe alınmaz")
    void doesNotLoadEntitiesJustToAggregate() {
        when(videoProgressRepository.findDistinctVideoIdsByUserId(USER_ID)).thenReturn(List.of(1L));
        when(videoRepository.findGenresByIdIn(List.of(1L))).thenReturn(List.of("Drama"));

        userStatsService.getStats(USER_ID);

        // Toplam DB'de hesaplanmalı (konumdan değil gerçek izleme süresinden), satırlar çekilmemeli.
        verify(videoWatchTimeRepository).sumWatchedSeconds(USER_ID);
        verify(videoProgressRepository, never()).sumPositionSecondsByUserId(anyLong());
        verify(videoProgressRepository, never()).findByUserIdOrderByUpdatedAtDesc(anyLong());
        // Tür için tam Video entity'si değil, sadece genre kolonu çekilmeli.
        verify(videoRepository, never()).findAllById(any());
    }
}
