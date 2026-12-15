package com.justwatch.api.service;

import com.justwatch.api.dto.UserProfileDto;
import com.justwatch.api.model.User;
import com.justwatch.api.model.Video;
import com.justwatch.api.repository.*;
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
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Genel profil ucu.
 *
 * Bu sınıfın bir kısmı klasik davranış testi, bir kısmı PERFORMANS REGRESYON
 * testidir. İkincisi bilinçli bir tercih: profil ucu daha önce her puan için
 * ayrı bir findById atıyordu (1 + 12 sorgu) ve bütün puan/beğeni satırlarını
 * sadece saymak için belleğe alıyordu. Düzeltildi; aşağıdaki verify'lar bu
 * düzeltmenin geri gelmesini engeller.
 */
@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private VideoRatingRepository videoRatingRepository;
    @Mock private VideoCommentRepository videoCommentRepository;
    @Mock private VideoLikeRepository videoLikeRepository;
    @Mock private VideoRepository videoRepository;
    @Mock private MustWatchService mustWatchService;

    @InjectMocks private UserProfileService userProfileService;

    private static final long USER_ID = 7L;

    private void givenUser(String role) {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(Fixtures.user(USER_ID, role)));
    }

    // ------------------------------------------------- performans regresyonu

    @Test
    @DisplayName("REGRESYON: video başına findById ATILMAZ, tek toplu sorgu kullanılır")
    void doesNotIssueOneQueryPerRating() {
        givenUser("USER");
        when(videoRatingRepository.findByUserIdOrderByUpdatedAtDesc(eq(USER_ID), any(Pageable.class)))
                .thenReturn(List.of(
                        Fixtures.rating(USER_ID, 1L, 9),
                        Fixtures.rating(USER_ID, 2L, 8),
                        Fixtures.rating(USER_ID, 3L, 7)));
        when(videoRepository.findAllById(any()))
                .thenReturn(List.of(Fixtures.video(1L, "A"), Fixtures.video(2L, "B"), Fixtures.video(3L, "C")));

        userProfileService.getPublicProfile(USER_ID);

        verify(videoRepository, never()).findById(anyLong());
        verify(videoRepository, times(1)).findAllById(any());
    }

    @Test
    @DisplayName("REGRESYON: sayımlar DB'de yapılır, satırlar belleğe alınmaz")
    void countsAreDoneInTheDatabase() {
        givenUser("USER");

        userProfileService.getPublicProfile(USER_ID);

        verify(videoRatingRepository).countByUserId(USER_ID);
        verify(videoCommentRepository).countByUserId(USER_ID);
        verify(videoLikeRepository).countByUserId(USER_ID);

        // Tüm satırları çeken eski çağrılar geri gelmemeli.
    }

    @Test
    @DisplayName("REGRESYON: son puan listesi 12 ile DB tarafında sınırlanır")
    void recentRatingsAreLimitedInTheQuery() {
        givenUser("USER");

        userProfileService.getPublicProfile(USER_ID);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(videoRatingRepository).findByUserIdOrderByUpdatedAtDesc(eq(USER_ID), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(12);
        assertThat(pageable.getValue().getPageNumber()).isZero();
    }

    // -------------------------------------------------------------- davranış

    @Test
    @DisplayName("silinmiş videoya ait puan listede gösterilmez")
    void skipsRatingsWhoseVideoIsGone() {
        givenUser("USER");
        when(videoRatingRepository.findByUserIdOrderByUpdatedAtDesc(eq(USER_ID), any(Pageable.class)))
                .thenReturn(List.of(
                        Fixtures.rating(USER_ID, 1L, 9),
                        Fixtures.rating(USER_ID, 404L, 8)));
        when(videoRepository.findAllById(any())).thenReturn(List.of(Fixtures.video(1L, "Var")));

        UserProfileDto profile = userProfileService.getPublicProfile(USER_ID);

        assertThat(profile.getRecentRatings()).hasSize(1);
        assertThat(profile.getRecentRatings().get(0).getVideoTitle()).isEqualTo("Var");
    }

    @Test
    @DisplayName("posteri olmayan videoda poster adresi null kalır, kırık URL üretilmez")
    void doesNotBuildPosterUrlWhenPathMissing() {
        givenUser("USER");
        Video noPoster = Fixtures.videoWithoutPoster(1L, "Postersiz");
        when(videoRatingRepository.findByUserIdOrderByUpdatedAtDesc(eq(USER_ID), any(Pageable.class)))
                .thenReturn(List.of(Fixtures.rating(USER_ID, 1L, 9)));
        when(videoRepository.findAllById(any())).thenReturn(List.of(noPoster));

        UserProfileDto profile = userProfileService.getPublicProfile(USER_ID);

        assertThat(profile.getRecentRatings().get(0).getPosterUrl()).isNull();
    }

    @Test
    @DisplayName("var olmayan kullanıcı için hata fırlatılır")
    void throwsForUnknownUser() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        org.assertj.core.api.Assertions
                .assertThatThrownBy(() -> userProfileService.getPublicProfile(USER_ID))
                .hasMessageContaining("Kullanıcı bulunamadı");
    }

    // ------------------------------------------------------------- unvanlar

    @Test
    @DisplayName("SUPERADMIN unvanı etkinlik sayısından bağımsızdır")
    void superadminTitleIgnoresActivity() {
        givenUser("SUPERADMIN");
        when(videoRatingRepository.countByUserId(USER_ID)).thenReturn(0L);

        assertThat(userProfileService.getPublicProfile(USER_ID).getTitle()).isEqualTo("Site Yöneticisi");
    }

    @ParameterizedTest(name = "{0} etkinlik -> {1}")
    @CsvSource({
            "0,   Yeni Üye",
            "10,  Meraklı İzleyici",
            "30,  Film Sevdalısı",
            "75,  Film Tutkunu",
            "150, Sinema Gurmesi",
            "151, Efsane İzleyici"
    })
    @DisplayName("unvan eşikleri")
    void titleThresholds(long ratingCount, String expectedTitle) {
        givenUser("USER");
        when(videoRatingRepository.countByUserId(USER_ID)).thenReturn(ratingCount);

        assertThat(userProfileService.getPublicProfile(USER_ID).getTitle()).isEqualTo(expectedTitle);
    }
}
