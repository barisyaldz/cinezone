package com.justwatch.api.service;

import com.justwatch.api.model.VideoLike;
import com.justwatch.api.repository.VideoLikeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;


import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Beğeni.
 *
 * Kritik nokta: like() IDEMPOTENT olmalı. İstemci aynı isteği iki kez
 * gönderdiğinde (çift tıklama, yeniden deneme, ağ tekrarı) ikinci satır
 * yazılmamalı; yoksa beğeni sayacı ve trend listesi şişirilebilir.
 */
@ExtendWith(MockitoExtension.class)
class VideoLikeServiceTest {

    @Mock private VideoLikeRepository videoLikeRepository;
    @Mock private WatchGateService watchGateService;

    @InjectMocks private VideoLikeService videoLikeService;

    @Test
    @DisplayName("ilk beğeni kaydedilir")
    void firstLikeIsPersisted() {
        when(videoLikeRepository.existsByUserIdAndVideoId(7L, 42L)).thenReturn(false);

        videoLikeService.like(7L, 42L);

        ArgumentCaptor<VideoLike> saved = ArgumentCaptor.forClass(VideoLike.class);
        verify(videoLikeRepository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(7L);
        assertThat(saved.getValue().getVideoId()).isEqualTo(42L);
    }

    @Test
    @DisplayName("20 dk izlenmemiş film beğenilemez")
    void likeRequiresWatchTime() {
        when(videoLikeRepository.existsByUserIdAndVideoId(7L, 42L)).thenReturn(false);
        doThrow(new com.justwatch.api.exception.ForbiddenException("20 dk"))
                .when(watchGateService).requireInteraction(7L, 42L, "Beğenmek");

        assertThatThrownBy(() -> videoLikeService.like(7L, 42L)).hasMessageContaining("20 dk");
        verify(videoLikeRepository, never()).save(any());
    }

    @Test
    @DisplayName("REGRESYON: zaten beğenilmiş videoya ikinci kayıt ATILMAZ (sayaç şişirilemez)")
    void likingTwiceDoesNotInsertASecondRow() {
        when(videoLikeRepository.existsByUserIdAndVideoId(7L, 42L)).thenReturn(true);

        videoLikeService.like(7L, 42L);

        verify(videoLikeRepository, never()).save(any());
    }

    @Test
    @DisplayName("beğeni kaldırma kullanıcı+video çiftine göre silinir (başkasının beğenisi silinmez)")
    void unlikeDeletesOnlyTheOwnPair() {
        videoLikeService.unlike(7L, 42L);

        verify(videoLikeRepository).deleteByUserIdAndVideoId(7L, 42L);
        verifyNoMoreInteractions(videoLikeRepository);
    }

    @Test
    @DisplayName("beğenilmemiş videoyu kaldırmak hata vermez (idempotent)")
    void unlikeIsIdempotent() {
        videoLikeService.unlike(7L, 999L);

        verify(videoLikeRepository).deleteByUserIdAndVideoId(7L, 999L);
    }

    @Test
    @DisplayName("eksik parametreler reddedilir ve veritabanına HİÇ gidilmez")
    void rejectsMissingParameters() {
        assertThatThrownBy(() -> videoLikeService.like(null, 1L)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> videoLikeService.like(1L, null)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> videoLikeService.unlike(null, 1L)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> videoLikeService.unlike(1L, null)).isInstanceOf(RuntimeException.class);

        verifyNoInteractions(videoLikeRepository);
    }
}
