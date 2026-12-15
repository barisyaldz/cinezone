package com.justwatch.api.web;

import com.justwatch.api.config.SecurityConfig;
import com.justwatch.api.controller.MeController;
import com.justwatch.api.exception.GlobalExceptionHandler;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.security.JWTAuthenticationFilter;
import com.justwatch.api.security.JWTUtil;
import com.justwatch.api.service.ProfileService;
import com.justwatch.api.service.UserStatsService;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP sözleşmesi: girdi doğrulama ve hata gövdesi.
 *
 * Doğrulama kuralları DTO anotasyonlarında duruyor; bir anotasyon silindiğinde
 * ya da sınır değeri değiştiğinde derleyici sessiz kalır. Bu testler sınırları
 * HTTP seviyesinde sabitler ve aynı zamanda GlobalExceptionHandler'in hata
 * gövdesi biçimini (status/error/details) doğrular.
 */
@WebMvcTest(controllers = MeController.class)
@Import({SecurityConfig.class, JWTAuthenticationFilter.class, GlobalExceptionHandler.class})
class MeControllerValidationTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JWTUtil jwtUtil;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private com.justwatch.api.repository.UserSanctionRepository userSanctionRepository;
    @MockitoBean private CurrentUserService currentUserService;
    @MockitoBean private ProfileService profileService;
    @MockitoBean private UserStatsService userStatsService;
    @MockitoBean private com.justwatch.api.service.SessionService sessionService;

    private static final String DISPLAY_NAME_URL = "/api/me";
    private static final String PASSWORD_URL = "/api/me/password";

    @Test
    @WithMockUser
    @DisplayName("çok kısa görünen ad 400 döner ve alan bazlı hata mesajı içerir")
    void rejectsTooShortDisplayName() throws Exception {
        mockMvc.perform(patch(DISPLAY_NAME_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"a\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("ValidationError"))
                .andExpect(jsonPath("$.details.displayName").exists());

        verify(profileService, never()).updateDisplayName(anyString());
    }

    @Test
    @WithMockUser
    @DisplayName("boş görünen ad 400 döner")
    void rejectsBlankDisplayName() throws Exception {
        mockMvc.perform(patch(DISPLAY_NAME_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"\"}"))
                .andExpect(status().isBadRequest());

        verify(profileService, never()).updateDisplayName(anyString());
    }

    @Test
    @WithMockUser
    @DisplayName("geçerli görünen ad servise iletilir")
    void acceptsValidDisplayName() throws Exception {
        when(profileService.updateDisplayName("Ada Lovelace"))
                .thenReturn(Fixtures.user(7L, "USER"));

        mockMvc.perform(patch(DISPLAY_NAME_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Ada Lovelace\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7));

        verify(profileService).updateDisplayName("Ada Lovelace");
    }

    @Test
    @WithMockUser
    @DisplayName("6 karakterden kısa yeni şifre 400 döner ve servise hiç gitmez")
    void rejectsShortNewPassword() throws Exception {
        mockMvc.perform(patch(PASSWORD_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"eskisifre\",\"newPassword\":\"123\"}"))
                .andExpect(status().isBadRequest());

        verify(profileService, never()).changePassword(anyString(), anyString());
    }

    @Test
    @WithMockUser
    @DisplayName("şifre değişince yeni token döner: işlemi yapan oturum açık kalır")
    void passwordChangeReturnsFreshToken() throws Exception {
        when(profileService.changePassword("eskisifre", "yenisifre")).thenReturn("yeni-token");

        mockMvc.perform(patch(PASSWORD_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"eskisifre\",\"newPassword\":\"yenisifre\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("yeni-token"));
    }

    @Test
    @WithMockUser
    @DisplayName("eski şifre boş bırakılamaz")
    void requiresOldPassword() throws Exception {
        mockMvc.perform(patch(PASSWORD_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"\",\"newPassword\":\"yenisifre\"}"))
                .andExpect(status().isBadRequest());

        verify(profileService, never()).changePassword(anyString(), anyString());
    }

    @Test
    @WithAnonymousUser
    @DisplayName("token'siz profil güncelleme denemesi doğrulamaya bile gelmeden reddedilir")
    void anonymousCannotUpdateProfile() throws Exception {
        mockMvc.perform(patch(DISPLAY_NAME_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Ada Lovelace\"}"))
                .andExpect(status().isUnauthorized());

        verify(profileService, never()).updateDisplayName(anyString());
    }
}
