package com.justwatch.api.web;

import com.justwatch.api.config.SecurityConfig;
import com.justwatch.api.controller.MeVideoCommentController;
import com.justwatch.api.controller.MeVideoLikeController;
import com.justwatch.api.controller.MeVideoProgressController;
import com.justwatch.api.controller.MeVideoRatingController;
import com.justwatch.api.exception.GlobalExceptionHandler;
import com.justwatch.api.repository.CommentLikeRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.VideoCommentRepository;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.security.JWTAuthenticationFilter;
import com.justwatch.api.security.JWTUtil;
import com.justwatch.api.service.VideoCommentService;
import com.justwatch.api.service.VideoLikeService;
import com.justwatch.api.service.VideoProgressService;
import com.justwatch.api.service.VideoRatingService;
import com.justwatch.api.service.WatchHistoryService;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kullanıcının YAZAN uçları: puan, beğeni, izleme konumu, yorum.
 *
 * Bu dört uç en sik çağrılan ve en çok veri yazan uçlardır. İki şeyi
 * sabitliyoruz:
 *  1) Sınır değerleri HTTP seviyesinde tutuluyor mu (puan 1-10, konum
 *     negatif olamaz, yorum 2-1000 karakter). Geçersiz istek servise HİÇ
 *     ulaşmamalı.
 *  2) Token'siz çağrı 401 döner; bu uçlar anonim kullanıcıya kapalı.
 */
@WebMvcTest(controllers = {
        MeVideoRatingController.class,
        MeVideoLikeController.class,
        MeVideoProgressController.class,
        MeVideoCommentController.class
})
@Import({SecurityConfig.class, JWTAuthenticationFilter.class, GlobalExceptionHandler.class})
class MeInteractionControllerValidationTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JWTUtil jwtUtil;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private com.justwatch.api.repository.UserSanctionRepository userSanctionRepository;
    @MockitoBean private CurrentUserService currentUserService;
    @MockitoBean private VideoRepository videoRepository;
    @MockitoBean private VideoRatingService videoRatingService;
    @MockitoBean private VideoLikeService videoLikeService;
    @MockitoBean private VideoProgressService videoProgressService;
    @MockitoBean private WatchHistoryService watchHistoryService;
    @MockitoBean private VideoCommentService videoCommentService;
    @MockitoBean private VideoCommentRepository videoCommentRepository;
    @MockitoBean private CommentLikeRepository commentLikeRepository;

    @Nested
    @DisplayName("PUT /api/me/ratings/{videoId}")
    class Rating {

        @Test
        @WithMockUser
        @DisplayName("geçerli puan servise iletilir")
        void validRatingReachesTheService() throws Exception {
            when(currentUserService.getCurrentUserId()).thenReturn(7L);
            when(videoRatingService.rate(7L, 42L, 9)).thenReturn(Fixtures.rating(7L, 42L, 9));

            mockMvc.perform(put("/api/me/ratings/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"rating\":9}"))
                    .andExpect(status().isOk());

            verify(videoRatingService).rate(7L, 42L, 9);
        }

        @ParameterizedTest(name = "puan={0}")
        @ValueSource(ints = {0, -1, 11, 999})
        @WithMockUser
        @DisplayName("aralık dışı puan 400 döner ve servise HİÇ gitmez")
        void outOfRangeRatingIsRejected(int rating) throws Exception {
            mockMvc.perform(put("/api/me/ratings/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"rating\":" + rating + "}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.rating").exists());

            verify(videoRatingService, never()).rate(anyLong(), anyLong(), anyInt());
        }

        @Test
        @WithMockUser
        @DisplayName("puan alanı eksikse 400 döner")
        void missingRatingIsRejected() throws Exception {
            mockMvc.perform(put("/api/me/ratings/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.rating").exists());

            verify(videoRatingService, never()).rate(anyLong(), anyLong(), anyInt());
        }

        @Test
        @WithAnonymousUser
        @DisplayName("token'siz puanlama 401 döner")
        void anonymousRatingIsUnauthorized() throws Exception {
            mockMvc.perform(put("/api/me/ratings/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"rating\":9}"))
                    .andExpect(status().isUnauthorized());

            verifyNoInteractions(videoRatingService);
        }

        @Test
        @WithMockUser
        @DisplayName("sayı olmayan videoId 400 döner, 500 DEĞİL")
        void nonNumericVideoIdYieldsBadRequest() throws Exception {
            mockMvc.perform(put("/api/me/ratings/abc")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"rating\":9}"))
                    .andExpect(status().isBadRequest());

            verify(videoRatingService, never()).rate(anyLong(), anyLong(), anyInt());
        }
    }

    @Nested
    @DisplayName("/api/me/likes/{videoId}")
    class Likes {

        @Test
        @WithMockUser
        @DisplayName("beğenme servise iletilir")
        void likeReachesTheService() throws Exception {
            when(currentUserService.getCurrentUserId()).thenReturn(7L);

            mockMvc.perform(post("/api/me/likes/42"))
                    .andExpect(status().is2xxSuccessful());

            verify(videoLikeService).like(7L, 42L);
        }

        @Test
        @WithMockUser
        @DisplayName("beğeni kaldırma servise iletilir")
        void unlikeReachesTheService() throws Exception {
            when(currentUserService.getCurrentUserId()).thenReturn(7L);

            mockMvc.perform(delete("/api/me/likes/42"))
                    .andExpect(status().is2xxSuccessful());

            verify(videoLikeService).unlike(7L, 42L);
        }

        @Test
        @WithAnonymousUser
        @DisplayName("token'siz beğenme 401 döner")
        void anonymousLikeIsUnauthorized() throws Exception {
            mockMvc.perform(post("/api/me/likes/42"))
                    .andExpect(status().isUnauthorized());

            verifyNoInteractions(videoLikeService);
        }
    }

    @Nested
    @DisplayName("PUT /api/me/progress/{videoId}")
    class Progress {

        @Test
        @WithMockUser
        @DisplayName("geçerli konum servise iletilir")
        void validProgressReachesTheService() throws Exception {
            when(currentUserService.getCurrentUserId()).thenReturn(7L);
            when(videoProgressService.saveProgress(7L, 42L, 615L, 7200L))
                    .thenReturn(Fixtures.progress(7L, 42L, 615L));

            mockMvc.perform(put("/api/me/progress/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"positionSeconds\":615,\"durationSeconds\":7200}"))
                    .andExpect(status().isOk());

            verify(videoProgressService).saveProgress(7L, 42L, 615L, 7200L);
        }

        @Test
        @WithMockUser
        @DisplayName("negatif konum 400 döner ve servise HİÇ gitmez")
        void negativePositionIsRejected() throws Exception {
            mockMvc.perform(put("/api/me/progress/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"positionSeconds\":-1,\"durationSeconds\":7200}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.positionSeconds").exists());

            verify(videoProgressService, never()).saveProgress(any(), any(), any(), any());
        }

        @Test
        @WithMockUser
        @DisplayName("sıfır süreli video reddedilir (yüzde hesabı bölme hatasına düşmez)")
        void zeroDurationIsRejected() throws Exception {
            mockMvc.perform(put("/api/me/progress/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"positionSeconds\":10,\"durationSeconds\":0}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.durationSeconds").exists());

            verify(videoProgressService, never()).saveProgress(any(), any(), any(), any());
        }

        @Test
        @WithMockUser
        @DisplayName("eksik alanlar 400 döner")
        void missingFieldsAreRejected() throws Exception {
            mockMvc.perform(put("/api/me/progress/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.positionSeconds").exists())
                    .andExpect(jsonPath("$.details.durationSeconds").exists());

            verify(videoProgressService, never()).saveProgress(any(), any(), any(), any());
        }

        @Test
        @WithAnonymousUser
        @DisplayName("token'siz konum kaydı 401 döner")
        void anonymousProgressIsUnauthorized() throws Exception {
            mockMvc.perform(put("/api/me/progress/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"positionSeconds\":10,\"durationSeconds\":7200}"))
                    .andExpect(status().isUnauthorized());

            verifyNoInteractions(videoProgressService);
        }
    }

    @Nested
    @DisplayName("/api/me/comments")
    class Comments {

        @Test
        @WithMockUser
        @DisplayName("çok kısa yorum 400 döner ve servise HİÇ gitmez")
        void tooShortCommentIsRejected() throws Exception {
            mockMvc.perform(post("/api/me/comments/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"comment\":\"a\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.comment").exists());

            verify(videoCommentService, never()).addComment(anyLong(), anyLong(), anyString());
        }

        @Test
        @WithMockUser
        @DisplayName("1000 karakteri aşan yorum reddedilir")
        void tooLongCommentIsRejected() throws Exception {
            mockMvc.perform(post("/api/me/comments/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"comment\":\"" + "a".repeat(1001) + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.comment").exists());

            verify(videoCommentService, never()).addComment(anyLong(), anyLong(), anyString());
        }

        @Test
        @WithMockUser
        @DisplayName("boş yorum reddedilir")
        void blankCommentIsRejected() throws Exception {
            mockMvc.perform(post("/api/me/comments/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"comment\":\"   \"}"))
                    .andExpect(status().isBadRequest());

            verify(videoCommentService, never()).addComment(anyLong(), anyLong(), anyString());
        }

        @Test
        @WithMockUser
        @DisplayName("yanıt ucu de aynı uzunluk kurallarına tabidir")
        void replyUsesTheSameValidationRules() throws Exception {
            mockMvc.perform(post("/api/me/replies/9")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"comment\":\"a\"}"))
                    .andExpect(status().isBadRequest());

            verify(videoCommentService, never()).addReply(anyLong(), anyLong(), anyString());
        }

        @Test
        @WithMockUser
        @DisplayName("düzenleme ucu de aynı uzunluk kurallarına tabidir")
        void editUsesTheSameValidationRules() throws Exception {
            mockMvc.perform(patch("/api/me/comments/9")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"comment\":\"a\"}"))
                    .andExpect(status().isBadRequest());

            verify(videoCommentService, never()).editComment(anyLong(), anyLong(), anyString());
        }

        @Test
        @WithAnonymousUser
        @DisplayName("token'siz yorum yazma 401 döner")
        void anonymousCommentIsUnauthorized() throws Exception {
            mockMvc.perform(post("/api/me/comments/42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"comment\":\"geçerli bir yorum\"}"))
                    .andExpect(status().isUnauthorized());

            verifyNoInteractions(videoCommentService);
        }

        @Test
        @WithAnonymousUser
        @DisplayName("token'siz yorum silme 401 döner")
        void anonymousDeleteIsUnauthorized() throws Exception {
            mockMvc.perform(delete("/api/me/comments/9"))
                    .andExpect(status().isUnauthorized());

            verifyNoInteractions(videoCommentService);
        }
    }
}
