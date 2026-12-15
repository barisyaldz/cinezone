package com.justwatch.api.web;

import com.justwatch.api.config.SecurityConfig;
import com.justwatch.api.controller.AuthController;
import com.justwatch.api.dto.AuthResponseDto;
import com.justwatch.api.dto.LoginRequestDto;
import com.justwatch.api.dto.RegisterRequestDto;
import com.justwatch.api.exception.GlobalExceptionHandler;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.security.JWTAuthenticationFilter;
import com.justwatch.api.security.JWTUtil;
import com.justwatch.api.service.UserService;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kayıt / giriş HTTP sözleşmesi.
 *
 * Bu uçlar TOKEN'SIZ erişilebilir, yani internetteki herkese açık. Girdi
 * doğrulaması buradaki tek kapıdır: bir @Valid ya da @Size anotasyonu
 * silindiğinde derleyici uyarmaz, sadece bu testler kırılır.
 *
 * Ayrıca doğrulama başarısız olduğunda isteğin servise HİÇ ulaşmaması
 * gerekir; aksi halde geçersiz veri şifre hash'leme ve e-posta gönderme
 * gibi pahalı işlemleri boşuna tetikler.
 */
@WebMvcTest(controllers = AuthController.class)
@Import({SecurityConfig.class, JWTAuthenticationFilter.class, GlobalExceptionHandler.class})
@WithAnonymousUser
class AuthControllerValidationTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JWTUtil jwtUtil;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private com.justwatch.api.repository.UserSanctionRepository userSanctionRepository;
    @MockitoBean private CurrentUserService currentUserService;
    @MockitoBean private UserService userService;
    @MockitoBean private com.justwatch.api.service.LoginChallengeService loginChallengeService;

    private static final String REGISTER = "/api/auth/register";
    private static final String LOGIN = "/api/auth/login";

    @Nested
    @DisplayName("POST /api/auth/register")
    class Register {

        @Test
        @DisplayName("geçerli kayıt servise iletilir ve 200 döner")
        void validRegistrationReachesTheService() throws Exception {
            mockMvc.perform(post(REGISTER)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"yeni@gmail.com","password":"gizli123","displayName":"Yeni Kullanıcı"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").exists());

            verify(userService).registerUser(any(RegisterRequestDto.class), any());
        }

        @ParameterizedTest(name = "şifre uzunluğu {0}")
        @ValueSource(ints = {0, 1, 5})
        @DisplayName("6 karakterden kısa şifre 400 döner ve servise HİÇ gitmez")
        void shortPasswordIsRejected(int length) throws Exception {
            String password = "a".repeat(length);

            mockMvc.perform(post(REGISTER)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"yeni@gmail.com\",\"password\":\"" + password
                                    + "\",\"displayName\":\"Yeni Kullanıcı\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("ValidationError"))
                    .andExpect(jsonPath("$.details.password").exists());

            verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("64 karakterden uzun şifre reddedilir (hash maliyeti sınırlanır)")
        void tooLongPasswordIsRejected() throws Exception {
            mockMvc.perform(post(REGISTER)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"yeni@gmail.com\",\"password\":\"" + "a".repeat(65)
                                    + "\",\"displayName\":\"Yeni Kullanıcı\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.password").exists());

            verifyNoInteractions(userService);
        }

        @ParameterizedTest(name = "e-posta: {0}")
        @ValueSource(strings = {"duzmetin", "@gmail.com", "boşluk lu@gmail.com"})
        @DisplayName("geçersiz biçimli e-posta reddedilir")
        void malformedEmailIsRejected(String email) throws Exception {
            mockMvc.perform(post(REGISTER)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email
                                    + "\",\"password\":\"gizli123\",\"displayName\":\"Yeni Kullanıcı\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.email").exists());

            verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("izin verilmeyen e-posta alan adı reddedilir (tek kullanımlık adresler)")
        void disallowedEmailDomainIsRejected() throws Exception {
            mockMvc.perform(post(REGISTER)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"birisi@tek-kullanimlik.xyz","password":"gizli123","displayName":"Yeni Kullanıcı"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.email").exists());

            verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("izin verilen alan adları kabul edilir")
        void allowedDomainIsAccepted() throws Exception {
            mockMvc.perform(post(REGISTER)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"ogrenci@ogr.atu.edu.tr","password":"gizli123","displayName":"Öğrenci"}
                                    """))
                    .andExpect(status().isOk());

            verify(userService).registerUser(any(RegisterRequestDto.class), any());
        }

        @ParameterizedTest(name = "görünen ad uzunluğu {0}")
        @ValueSource(ints = {0, 1, 51})
        @DisplayName("görünen ad 2-50 karakter aralığı dışındaysa reddedilir")
        void displayNameLengthIsEnforced(int length) throws Exception {
            mockMvc.perform(post(REGISTER)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"yeni@gmail.com\",\"password\":\"gizli123\",\"displayName\":\""
                                    + "a".repeat(length) + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.displayName").exists());

            verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("eksik alanların HEPSI tek yanıtta bildirilir")
        void allMissingFieldsAreReportedAtOnce() throws Exception {
            mockMvc.perform(post(REGISTER)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.email").exists())
                    .andExpect(jsonPath("$.details.password").exists())
                    .andExpect(jsonPath("$.details.displayName").exists());

            verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("bozuk JSON gövdesi 400 döner, 500 DEĞİL")
        void malformedJsonYieldsBadRequest() throws Exception {
            mockMvc.perform(post(REGISTER)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{bu json değil"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(userService);
        }
    }

    @Nested
    @DisplayName("POST /api/auth/login")
    class Login {

        @Test
        @DisplayName("geçerli giriş token döndürür")
        void validLoginReturnsToken() throws Exception {
            when(userService.authenticateUser(any(LoginRequestDto.class), anyString(), any()))
                    .thenReturn(new AuthResponseDto(1L, "user@gmail.com", "User", "USER", "jwt-token"));

            mockMvc.perform(post(LOGIN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"user@gmail.com","password":"gizli123"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.token").value("jwt-token"));
        }

        @Test
        @DisplayName("boş şifre ile giriş denemesi servise HİÇ gitmez (boşuna hash hesaplanmaz)")
        void blankPasswordNeverReachesTheService() throws Exception {
            mockMvc.perform(post(LOGIN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"user@gmail.com","password":""}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.password").exists());

            verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("geçersiz e-posta biçimi ile giriş denemesi reddedilir")
        void malformedEmailIsRejected() throws Exception {
            mockMvc.perform(post(LOGIN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"düzmetin","password":"gizli123"}
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("giriş uçları token GEREKTIRMEZ (anonim erişim açık kalmalı)")
        void loginIsReachableWithoutAuthentication() throws Exception {
            when(userService.authenticateUser(any(LoginRequestDto.class), anyString(), any()))
                    .thenReturn(new AuthResponseDto(1L, "user@gmail.com", "User", "USER", "jwt-token"));

            mockMvc.perform(post(LOGIN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"user@gmail.com","password":"gizli123"}
                                    """))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("şifre sıfırlama uçları")
    class PasswordReset {

        @Test
        @DisplayName("şifre sıfırlama isteği geçersiz e-posta ile reddedilir")
        void forgotPasswordValidatesEmail() throws Exception {
            mockMvc.perform(post("/api/auth/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"düzmetin\"}"))
                    .andExpect(status().isBadRequest());

            verify(userService, never()).forgotPassword(anyString());
        }

        @Test
        @DisplayName("geçerli e-posta ile şifre sıfırlama isteği servise iletilir")
        void forgotPasswordReachesTheService() throws Exception {
            mockMvc.perform(post("/api/auth/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"user@gmail.com\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").exists());

            verify(userService).forgotPassword("user@gmail.com");
        }

        @Test
        @DisplayName("yeni şifre kısa ise sıfırlama reddedilir")
        void resetPasswordEnforcesMinimumLength() throws Exception {
            mockMvc.perform(post("/api/auth/reset-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"token":"abc","newPassword":"123"}
                                    """))
                    .andExpect(status().isBadRequest());

            verify(userService, never()).resetPassword(anyString(), anyString());
        }
    }
}
