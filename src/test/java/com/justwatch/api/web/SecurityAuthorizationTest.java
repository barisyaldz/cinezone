package com.justwatch.api.web;

import com.justwatch.api.config.SecurityConfig;
import com.justwatch.api.controller.AdminCommentController;
import com.justwatch.api.controller.AdminSanctionController;
import com.justwatch.api.controller.AdminUserController;
import com.justwatch.api.controller.MeController;
import com.justwatch.api.controller.UserProfileController;
import com.justwatch.api.controller.VideoDiscoveryController;
import com.justwatch.api.dto.UserProfileDto;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.security.JWTAuthenticationFilter;
import com.justwatch.api.security.JWTUtil;
import com.justwatch.api.service.*;
import com.justwatch.api.support.Fixtures;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Yetkilendirme matrisi.
 *
 * EKSIKLER.txt'teki "Yetkilendirme testi SIFIR" maddesinin karşılığı.
 *
 * Neden bu kadar önemli: yetkilendirme hataları SESSIZDIR. SecurityConfig'te
 * bir satırın yeri değiştiğinde ya da yeni bir uç eklendiğinde uygulama
 * çalışmaya devam eder, sadece olmaması gereken birine kapı açılır. Manuel
 * deneme bunu yakalamaz çünkü kimse her sürümde her rolü tek tek denemez.
 *
 * Kurulum notu: JWT filtresi GERÇEK hâliyle yükleniyor (sahte değil), sadece
 * bağımlılıkları taklit ediliyor. Böylece "Authorization başlığı olmayan istek"
 * ile "geçersiz token taşıyan istek" arasındaki fark da test edilebiliyor.
 */
@WebMvcTest(controllers = {
        MeController.class,
        AdminUserController.class,
        AdminSanctionController.class,
        AdminCommentController.class,
        com.justwatch.api.controller.BanCountdownController.class,
        UserProfileController.class,
        VideoDiscoveryController.class,
        com.justwatch.api.controller.AdminAuditController.class,
        com.justwatch.api.controller.AdminUserActivityController.class,
        com.justwatch.api.controller.TmdbController.class
})
@Import({SecurityConfig.class, JWTAuthenticationFilter.class})
class SecurityAuthorizationTest {

    @Autowired private MockMvc mockMvc;

    // JWT filtresinin bağımlılıkları
    @MockitoBean private JWTUtil jwtUtil;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private com.justwatch.api.repository.UserSanctionRepository userSanctionRepository;

    // Controller bağımlılıkları
    @MockitoBean private CurrentUserService currentUserService;
    @MockitoBean private ProfileService profileService;
    @MockitoBean private UserStatsService userStatsService;
    @MockitoBean private com.justwatch.api.service.SessionService sessionService;
    @MockitoBean private com.justwatch.api.service.AuditService auditService;
    @MockitoBean private com.justwatch.api.service.CatalogCache catalogCache;
    @MockitoBean private com.justwatch.api.service.AdminUserActivityService adminUserActivityService;
    @MockitoBean private com.justwatch.api.service.TmdbService tmdbService;
    @MockitoBean private AdminUserService adminUserService;
    @MockitoBean private NotificationService notificationService;
    @MockitoBean private UserProfileService userProfileService;
    @MockitoBean private com.justwatch.api.service.TagService tagService;
    @MockitoBean private VideoRepository videoRepository;
    @MockitoBean private ModerationService moderationService;
    @MockitoBean private AdminCommentService adminCommentService;
    @MockitoBean private com.justwatch.api.service.BanCountdownService banCountdownService;

    @BeforeEach
    void stubHappyPaths() {
        User current = Fixtures.user(7L, "USER");
        lenient().when(currentUserService.getCurrentUser()).thenReturn(current);
        lenient().when(currentUserService.getCurrentUserId()).thenReturn(7L);
        lenient().when(userProfileService.getPublicProfile(anyLong())).thenReturn(new UserProfileDto());
        lenient().when(adminUserService.listUsers(any(), anyInt(), anyInt()))
                .thenReturn(new PageImpl<>(List.of()));
        lenient().when(videoRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(emptyVideoPage());
    }

    private static Page<com.justwatch.api.model.Video> emptyVideoPage() {
        return new PageImpl<>(List.of());
    }

    // ------------------------------------------------------------ herkese açık

    @Nested
    @DisplayName("Herkese açık uçlar")
    class PublicEndpoints {

        @Test
        @WithAnonymousUser
        @DisplayName("film arama token'siz çalışır")
        void searchIsPublic() throws Exception {
            mockMvc.perform(get("/api/videos/search").param("query", "matrix"))
                    .andExpect(status().isOk());
        }

        @Test
        @WithAnonymousUser
        @DisplayName("e-postadaki ban sayacı token'siz açılır (e-posta istemcisi oturum taşımaz), önbelleğe alınmaz")
        void banCountdownIsPublicAndUncached() throws Exception {
            when(banCountdownService.verify(5L, "imza")).thenReturn(true);
            when(banCountdownService.gifFor(5L)).thenReturn(new byte[]{'G', 'I', 'F'});

            mockMvc.perform(get("/api/public/ban-countdown/5.gif").param("t", "imza"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", "image/gif"))
                    .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
        }

        @Test
        @WithAnonymousUser
        @DisplayName("ban sayacı: imza yanlışsa 404 (başkasının ban bitişi okunamaz)")
        void banCountdownRejectsBadSignature() throws Exception {
            mockMvc.perform(get("/api/public/ban-countdown/5.gif").param("t", "uydurma"))
                    .andExpect(status().isNotFound());
            org.mockito.Mockito.verify(banCountdownService, org.mockito.Mockito.never()).gifFor(anyLong());
        }

        @Test
        @WithAnonymousUser
        @DisplayName("genel kullanıcı profili token'siz görüntülenir")
        void publicProfileIsPublic() throws Exception {
            mockMvc.perform(get("/api/users/1")).andExpect(status().isOk());
        }
    }

    // ------------------------------------------------------- giriş gerektiren

    @Nested
    @DisplayName("Giriş gerektiren uçlar")
    class AuthenticatedEndpoints {

        @Test
        @WithAnonymousUser
        @DisplayName("token'siz kimse oturum kapatamaz")
        void revokeRequiresAuthentication() throws Exception {
            mockMvc.perform(post("/api/me/sessions/revoke").contentType("application/json").content("{\"keepCurrent\":true}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @WithAnonymousUser
        @DisplayName("token'siz /api/me isteği 401 döner")
        void meRequiresAuthentication() throws Exception {
            mockMvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        }

        @Test
        @WithMockUser(roles = "USER")
        @DisplayName("giriş yapmış kullanıcı /api/me'ye erişir")
        void meIsReachableForAuthenticatedUser() throws Exception {
            mockMvc.perform(get("/api/me")).andExpect(status().isOk());
        }

        @Test
        @WithAnonymousUser
        @DisplayName("token'siz istatistik isteği 401 döner")
        void statsRequireAuthentication() throws Exception {
            mockMvc.perform(get("/api/me/stats")).andExpect(status().isUnauthorized());
        }
    }

    // --------------------------------------------------------- yönetici uçları

    @Nested
    @DisplayName("Yönetici uçları")
    class AdminEndpoints {

        @Test
        @WithAnonymousUser
        @DisplayName("token'siz yönetici isteği 401 döner")
        void adminRequiresAuthentication() throws Exception {
            mockMvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        }

        @Test
        @WithMockUser(roles = "USER")
        @DisplayName("normal kullanıcı yönetici ucuna erişemez (403)")
        void regularUserIsForbidden() throws Exception {
            mockMvc.perform(get("/api/admin/users")).andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(roles = "ADMIN")
        @DisplayName("ADMIN yönetici ucuna erişir")
        void adminIsAllowed() throws Exception {
            mockMvc.perform(get("/api/admin/users")).andExpect(status().isOk());
        }

        @Test
        @WithMockUser(roles = "SUPERADMIN")
        @DisplayName("SUPERADMIN yönetici ucuna erişir")
        void superadminIsAllowed() throws Exception {
            mockMvc.perform(get("/api/admin/users")).andExpect(status().isOk());
        }

        @Test
        @WithMockUser(roles = "USER")
        @DisplayName("normal kullanıcı başka bir hesabı SİLEMEZ (403)")
        void regularUserCannotDeleteAccounts() throws Exception {
            mockMvc.perform(delete("/api/admin/users/5")).andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(roles = "USER")
        @DisplayName("normal kullanıcı yaptırım uygulayamaz, yaptırım geçmişini göremez, kaldıramaz")
        void regularUserCannotModerate() throws Exception {
            mockMvc.perform(get("/api/admin/users/5/sanctions")).andExpect(status().isForbidden());
            mockMvc.perform(post("/api/admin/users/5/sanctions").contentType("application/json")
                    .content("{\"type\":\"BAN\"}")).andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/admin/sanctions/1")).andExpect(status().isForbidden());
            org.mockito.Mockito.verifyNoInteractions(moderationService);
        }

        @Test
        @WithMockUser(roles = "ADMIN")
        @DisplayName("ADMIN yaptırım uygular (kurallar serviste)")
        void adminCanModerate() throws Exception {
            mockMvc.perform(post("/api/admin/users/5/sanctions").contentType("application/json")
                    .content("{\"type\":\"TIMEOUT\",\"reason\":\"hakaret\",\"durationMinutes\":60}"))
                    .andExpect(status().isOk());
            org.mockito.Mockito.verify(moderationService).apply(7L, 5L,
                    com.justwatch.api.model.SanctionType.TIMEOUT, "hakaret", 60, null);
        }

        @Test
        @WithMockUser(roles = "USER")
        @DisplayName("normal kullanıcı yorumu spoiler olarak işaretleyemez")
        void regularUserCannotMarkSpoiler() throws Exception {
            mockMvc.perform(patch("/api/admin/comments/9/spoiler").contentType("application/json")
                    .content("{\"spoiler\":true}")).andExpect(status().isForbidden());
            org.mockito.Mockito.verifyNoInteractions(adminCommentService);
        }

        @Test
        @WithMockUser(roles = "ADMIN")
        @DisplayName("ADMIN yorumu spoiler olarak işaretler")
        void adminCanMarkSpoiler() throws Exception {
            mockMvc.perform(patch("/api/admin/comments/9/spoiler").contentType("application/json")
                    .content("{\"spoiler\":true}")).andExpect(status().isOk());
            org.mockito.Mockito.verify(adminCommentService).setSpoiler(7L, 9L, true);
        }

        @Test
        @WithMockUser(roles = "ADMIN")
        @DisplayName("DENETİM KAYDI: ADMIN işlem geçmişini okuyamaz")
        void adminCannotReadAudit() throws Exception {
            mockMvc.perform(get("/api/admin/audit")).andExpect(status().isForbidden());
            mockMvc.perform(get("/api/admin/audit/filters")).andExpect(status().isForbidden());
            org.mockito.Mockito.verifyNoInteractions(auditService);
        }

        @Test
        @WithMockUser(roles = "SUPERADMIN")
        @DisplayName("DENETİM KAYDI: site yöneticisi okur, kimse silemez")
        void superadminReadsAudit() throws Exception {
            mockMvc.perform(get("/api/admin/audit")).andExpect(status().isOk());
            mockMvc.perform(delete("/api/admin/audit/1")).andExpect(status().isNotFound());
        }

        @Test
        @WithMockUser(roles = "USER")
        @DisplayName("kullanıcı, başkasının etkinliğini (puan, giriş, şikâyet) göremez")
        void userCannotReadActivity() throws Exception {
            for (String part : List.of("summary", "ratings", "likes", "watchlist", "must-watch", "watch-time", "logins", "reports")) {
                mockMvc.perform(get("/api/admin/users/5/activity/" + part)).andExpect(status().isForbidden());
            }
            org.mockito.Mockito.verifyNoInteractions(adminUserActivityService);
        }

        @Test
        @WithMockUser(roles = "ADMIN")
        @DisplayName("EMNİYET AĞI: kendi kaydını yazmayan yönetici işlemi genel kayıt bırakır, okuma bırakmaz")
        void unrecordedActionLeavesFallbackEntry() throws Exception {
            mockMvc.perform(delete("/api/admin/comments/9")).andExpect(status().is2xxSuccessful());
            org.mockito.Mockito.verify(auditService).record(eq(com.justwatch.api.model.AuditAction.OTHER), any(), any(String[].class));

            org.mockito.Mockito.clearInvocations(auditService);
            mockMvc.perform(get("/api/admin/users")).andExpect(status().isOk());
            org.mockito.Mockito.verifyNoInteractions(auditService);
        }

        @Test
        @WithMockUser(roles = "USER")
        @DisplayName("TMDB içe aktarma uçları normal kullanıcıya kapalı")
        void tmdbIsAdminOnly() throws Exception {
            mockMvc.perform(get("/api/tmdb/search").param("query", "x"))
                    .andExpect(status().isForbidden());
        }
    }

    // ------------------------------------------------------------ JWT filtresi

    @Nested
    @DisplayName("JWT filtresi")
    class JwtFilter {

        @Test
        @DisplayName("geçersiz token anonim sayılır, korumalı uç 401 döner")
        void invalidTokenIsTreatedAsAnonymous() throws Exception {
            when(jwtUtil.validateToken("bozuk-token")).thenReturn(false);

            mockMvc.perform(get("/api/me").header("Authorization", "Bearer bozuk-token"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("geçerli token ile korumalı uca erişilir")
        void validTokenGrantsAccess() throws Exception {
            givenValidTokenFor(Fixtures.user(7L, "USER"));

            mockMvc.perform(get("/api/me").header("Authorization", "Bearer gecerli"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("devre dışı bırakılan hesabın token'i ise yaramaz")
        void disabledAccountTokenIsRejected() throws Exception {
            User disabled = Fixtures.user(7L, "USER");
            disabled.setEnabled(false);
            givenValidTokenFor(disabled);

            mockMvc.perform(get("/api/me").header("Authorization", "Bearer gecerli"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("BAN: yasaklı hesabın token'i süresi dolmadan da hemen işe yaramaz olur")
        void bannedAccountTokenIsRejected() throws Exception {
            User banned = Fixtures.user(7L, "USER");
            givenValidTokenFor(banned);
            when(userSanctionRepository.isBanned(eq(7L), any())).thenReturn(true);

            mockMvc.perform(get("/api/me").header("Authorization", "Bearer gecerli"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("token'daki rol yetkilendirmede kullanılır: USER yönetici ucuna giremez")
        void roleFromTokenIsEnforced() throws Exception {
            givenValidTokenFor(Fixtures.user(7L, "USER"));

            mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer gecerli"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("ADMIN rollü token yönetici ucunu açar")
        void adminTokenOpensAdminEndpoint() throws Exception {
            givenValidTokenFor(Fixtures.user(7L, "ADMIN"));
            givenClaim(com.justwatch.api.security.JWTUtil.CLAIM_TWO_FACTOR, true);

            mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer gecerli"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("İKİ ADIM: kod girilmeden alınmış yönetici token'ı hiçbir korumalı uçta çalışmaz")
        void adminTokenWithoutCodeIsRejected() throws Exception {
            givenValidTokenFor(Fixtures.user(7L, "ADMIN"));

            mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer gecerli"))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(get("/api/me").header("Authorization", "Bearer gecerli"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("TÜM CİHAZLARDAN ÇIK: eski sürümlü token reddedilir, yeni sürümlü geçer")
        void revokedTokenIsRejected() throws Exception {
            User user = Fixtures.user(7L, "USER");
            user.setTokenVersion(3);
            givenValidTokenFor(user);
            mockMvc.perform(get("/api/me").header("Authorization", "Bearer gecerli")).andExpect(status().isUnauthorized());

            givenClaim(com.justwatch.api.security.JWTUtil.CLAIM_VERSION, 2);
            mockMvc.perform(get("/api/me").header("Authorization", "Bearer gecerli")).andExpect(status().isUnauthorized());

            givenClaim(com.justwatch.api.security.JWTUtil.CLAIM_VERSION, 3);
            mockMvc.perform(get("/api/me").header("Authorization", "Bearer gecerli")).andExpect(status().isOk());
        }

        private void givenClaim(String name, Object value) {
            Claims claims = jwtUtil.getClaims("gecerli");
            when(claims.get(name)).thenReturn(value);
        }

        @Test
        @DisplayName("ŞİFRE DEĞİŞİKLİĞİ: önceden alınmış token (çalınmış oturum) hemen geçersiz olur")
        void tokenIssuedBeforePasswordChangeIsRejected() throws Exception {
            User user = Fixtures.user(7L, "USER");
            user.setPasswordChangedAt(CHANGED_AT);
            givenValidTokenFor(user, CHANGED_AT.minusSeconds(1));

            mockMvc.perform(get("/api/me").header("Authorization", "Bearer gecerli"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("şifre değişikliğiyle aynı saniyede verilen yeni token geçerlidir (JWT tarihi saniyelik)")
        void tokenIssuedRightAfterPasswordChangeIsAccepted() throws Exception {
            User user = Fixtures.user(7L, "USER");
            user.setPasswordChangedAt(CHANGED_AT);
            givenValidTokenFor(user, CHANGED_AT.withNano(0));

            mockMvc.perform(get("/api/me").header("Authorization", "Bearer gecerli"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("var olmayan adres 404 döner, sunucu hatası (500) değil")
        void unknownPathIsNotFound() throws Exception {
            givenValidTokenFor(Fixtures.user(7L, "USER"));

            mockMvc.perform(get("/api/boyle-bir-adres-yok").header("Authorization", "Bearer gecerli"))
                    .andExpect(status().isNotFound());
        }

        private static final LocalDateTime CHANGED_AT = LocalDateTime.of(2026, 3, 1, 12, 0, 0, 700_000_000);

        private void givenValidTokenFor(User user, LocalDateTime issuedAt) {
            givenValidTokenFor(user);
            when(jwtUtil.getClaims("gecerli").getIssuedAt())
                    .thenReturn(Date.from(issuedAt.atZone(ZoneId.systemDefault()).toInstant()));
        }

        private void givenValidTokenFor(User user) {
            Claims claims = org.mockito.Mockito.mock(Claims.class);
            when(claims.getSubject()).thenReturn(user.getEmail());
            when(jwtUtil.validateToken("gecerli")).thenReturn(true);
            when(jwtUtil.getClaims("gecerli")).thenReturn(claims);
            when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        }
    }
}
