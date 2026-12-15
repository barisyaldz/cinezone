package com.justwatch.api.web;

import com.justwatch.api.config.SecurityConfig;
import com.justwatch.api.controller.MessageController;
import com.justwatch.api.controller.ReportController;
import com.justwatch.api.controller.VideoBrowseController;
import com.justwatch.api.dto.MessageDto;
import com.justwatch.api.exception.GlobalExceptionHandler;
import com.justwatch.api.model.Video;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.security.JWTAuthenticationFilter;
import com.justwatch.api.security.JWTUtil;
import com.justwatch.api.service.MessageService;
import com.justwatch.api.service.ReportService;
import com.justwatch.api.service.VideoBrowseService;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Mesajlaşma, şikayet ve film listeleme uçlarının HTTP sözleşmesi.
 *
 * Uç ayrı kapıyı sabitler:
 *  - Mesajlaşma ve şikayet uçları GİRİŞ ISTER; anonim çağrı 401 olmalı.
 *  - Film listeleme ucu HERKESE AÇIK olmalı (anasayfa token'siz yüklenir);
 *    bu kural yanlışlıkla "authenticated" yapılırsa site anonim ziyaretçiye
 *    komple boş görünür.
 *  - Sorgu parametreleri servise olduğu gibi geçmeli; sınırlama servis
 *    katmanında yapılıyor (bkz. VideoBrowseServiceTest).
 */
@WebMvcTest(controllers = {MessageController.class, ReportController.class, VideoBrowseController.class})
@Import({SecurityConfig.class, JWTAuthenticationFilter.class, GlobalExceptionHandler.class})
class SocialControllerValidationTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JWTUtil jwtUtil;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private com.justwatch.api.repository.UserSanctionRepository userSanctionRepository;
    @MockitoBean private CurrentUserService currentUserService;
    @MockitoBean private MessageService messageService;
    @MockitoBean private ReportService reportService;
    @MockitoBean private VideoBrowseService videoBrowseService;

    @Nested
    @DisplayName("POST /api/me/messages/{userId}")
    class SendMessage {

        @Test
        @WithMockUser
        @DisplayName("geçerli mesaj servise iletilir")
        void validMessageReachesTheService() throws Exception {
            when(currentUserService.getCurrentUserId()).thenReturn(7L);
            when(messageService.sendMessage(7L, 99L, "merhaba")).thenReturn(new MessageDto());

            mockMvc.perform(post("/api/me/messages/99")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"content\":\"merhaba\"}"))
                    .andExpect(status().isOk());

            verify(messageService).sendMessage(7L, 99L, "merhaba");
        }

        @Test
        @WithMockUser
        @DisplayName("boş mesaj 400 döner ve servise HİÇ gitmez")
        void blankMessageIsRejected() throws Exception {
            mockMvc.perform(post("/api/me/messages/99")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"content\":\"   \"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.content").exists());

            verify(messageService, never()).sendMessage(anyLong(), anyLong(), anyString());
        }

        @Test
        @WithMockUser
        @DisplayName("2000 karakteri aşan mesaj reddedilir")
        void tooLongMessageIsRejected() throws Exception {
            mockMvc.perform(post("/api/me/messages/99")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"content\":\"" + "a".repeat(2001) + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.content").exists());

            verify(messageService, never()).sendMessage(anyLong(), anyLong(), anyString());
        }

        @Test
        @WithAnonymousUser
        @DisplayName("token'siz mesaj gönderme 401 döner")
        void anonymousSendIsUnauthorized() throws Exception {
            mockMvc.perform(post("/api/me/messages/99")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"content\":\"merhaba\"}"))
                    .andExpect(status().isUnauthorized());

            verifyNoInteractions(messageService);
        }

        @Test
        @WithAnonymousUser
        @DisplayName("token'siz sohbet listesi 401 döner")
        void anonymousConversationsAreUnauthorized() throws Exception {
            mockMvc.perform(get("/api/me/messages/conversations"))
                    .andExpect(status().isUnauthorized());

            verifyNoInteractions(messageService);
        }

        @Test
        @WithMockUser
        @DisplayName("eski mesajlar için before parametresi servise olduğu gibi geçirilir")
        void beforeParameterIsForwarded() throws Exception {
            when(currentUserService.getCurrentUserId()).thenReturn(7L);
            when(messageService.getMessages(7L, 99L, 120L)).thenReturn(List.of());

            mockMvc.perform(get("/api/me/messages/99").param("before", "120"))
                    .andExpect(status().isOk());

            verify(messageService).getMessages(7L, 99L, 120L);
        }
    }

    @Nested
    @DisplayName("POST /api/reports")
    class SubmitReport {

        private static final String VALID_BODY = """
                {"type":"VIDEO","targetId":42,"message":"Bu içerik uygunsuz ve kaldırılmalı."}
                """;

        @Test
        @WithMockUser
        @DisplayName("geçerli bildirim servise iletilir")
        void validReportReachesTheService() throws Exception {
            when(currentUserService.getCurrentUser()).thenReturn(Fixtures.user(7L, "USER"));

            mockMvc.perform(post("/api/reports")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_BODY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").exists());

            verify(reportService).submit(eq(7L), anyString(), eq("VIDEO"), eq(42L), anyString());
        }

        @ParameterizedTest(name = "tip={0}")
        @ValueSource(strings = {"SPAM", "video", "comment", "DELETE"})
        @WithMockUser
        @DisplayName("izin listesi dışındaki bildirim tipi 400 döner")
        void unknownTypeIsRejected(String type) throws Exception {
            mockMvc.perform(post("/api/reports")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"type\":\"" + type
                                    + "\",\"targetId\":42,\"message\":\"Bu içerik uygunsuz ve kaldırılmalı.\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.type").exists());

            verifyNoInteractions(reportService);
        }

        @Test
        @WithMockUser
        @DisplayName("10 karakterden kısa şikayet metni reddedilir (boş bildirim yığılması önlenir)")
        void tooShortMessageIsRejected() throws Exception {
            mockMvc.perform(post("/api/reports")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"type":"VIDEO","targetId":42,"message":"kötü"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.message").exists());

            verifyNoInteractions(reportService);
        }

        @Test
        @WithMockUser
        @DisplayName("hedef id'si olmayan bildirim reddedilir")
        void missingTargetIdIsRejected() throws Exception {
            mockMvc.perform(post("/api/reports")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"type":"VIDEO","message":"Bu içerik uygunsuz ve kaldırılmalı."}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.targetId").exists());

            verifyNoInteractions(reportService);
        }

        @Test
        @WithAnonymousUser
        @DisplayName("token'siz bildirim 401 döner (anonim şikayet yağmuru önlenir)")
        void anonymousReportIsUnauthorized() throws Exception {
            mockMvc.perform(post("/api/reports")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_BODY))
                    .andExpect(status().isUnauthorized());

            verifyNoInteractions(reportService);
        }
    }

    @Nested
    @DisplayName("GET /api/videos")
    class Browse {

        @Test
        @WithAnonymousUser
        @DisplayName("film listesi TOKEN'SIZ erişilebilir (anasayfa anonim yüklenir)")
        void browseIsPublic() throws Exception {
            when(videoBrowseService.browse(any(), any(), any(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of()));

            mockMvc.perform(get("/api/videos"))
                    .andExpect(status().isOk());
        }

        @Test
        @WithAnonymousUser
        @DisplayName("sorgu parametreleri servise olduğu gibi geçirilir")
        void queryParametersAreForwarded() throws Exception {
            when(videoBrowseService.browse(any(), any(), any(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of()));

            mockMvc.perform(get("/api/videos")
                            .param("query", "matrix")
                            .param("genre", "Action")
                            .param("page", "2")
                            .param("size", "30")
                            .param("sort", "rating"))
                    .andExpect(status().isOk());

            verify(videoBrowseService).browse("matrix", "Action", 2, 30, "rating");
        }

        @Test
        @WithAnonymousUser
        @DisplayName("parametre verilmezse servise null geçirilir (varsayılanlar serviste)")
        void missingParametersBecomeNull() throws Exception {
            when(videoBrowseService.browse(any(), any(), any(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of()));

            mockMvc.perform(get("/api/videos"))
                    .andExpect(status().isOk());

            verify(videoBrowseService).browse(null, null, null, null, null);
        }

        @Test
        @WithAnonymousUser
        @DisplayName("sayı olmayan sayfa parametresi 400 döner, 500 DEĞİL")
        void nonNumericPageYieldsBadRequest() throws Exception {
            mockMvc.perform(get("/api/videos").param("page", "abc"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(videoBrowseService);
        }

        @Test
        @WithAnonymousUser
        @DisplayName("geçersiz sıralama anahtarı 400 döner (servisin hatası 500'e dönüşmez)")
        void invalidSortYieldsBadRequest() throws Exception {
            when(videoBrowseService.browse(any(), any(), any(), any(), any()))
                    .thenThrow(new IllegalArgumentException("Invalid sort: hack"));

            mockMvc.perform(get("/api/videos").param("sort", "hack"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @WithAnonymousUser
        @DisplayName("liste kart alanlarıyla döner")
        void resultsAreMappedToCards() throws Exception {
            Video video = Fixtures.video(42L, "Matrix");
            when(videoBrowseService.browse(any(), any(), any(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(video)));

            mockMvc.perform(get("/api/videos"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].id").value(42))
                    .andExpect(jsonPath("$.content[0].title").value("Matrix"));
        }
    }
}
