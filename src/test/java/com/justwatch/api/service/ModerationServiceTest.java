package com.justwatch.api.service;

import com.justwatch.api.exception.ForbiddenException;
import com.justwatch.api.model.SanctionType;
import com.justwatch.api.model.User;
import com.justwatch.api.model.UserSanction;
import com.justwatch.api.model.BannedIp;
import com.justwatch.api.repository.BannedIpRepository;
import com.justwatch.api.repository.LoginHistoryRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.UserSanctionRepository;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.*;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Kullanıcı yaptırımları. Kritik noktalar:
 *  - yetki hiyerarşisi: kendine, site yöneticisine yaptırım yok; admine yalnız site yöneticisi;
 *  - süre hesabı ve "süresiz";
 *  - TIMEOUT hem yorumu hem mesajı kapatır, yorum yasağı mesajı kapatmaz (ve tersi);
 *  - kullanıcı her yaptırımda bildirim alır.
 */
@ExtendWith(MockitoExtension.class)
class ModerationServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 8, 20, 0);

    @Mock private UserSanctionRepository sanctionRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;
    @Mock private LoginHistoryRepository loginHistoryRepository;
    @Mock private BannedIpRepository bannedIpRepository;
    @Mock private EmailService emailService;
    @Mock private BanCountdownService countdownService;
    @Mock private AuditService auditService;
    private ModerationService service;

    private final User superadmin = Fixtures.user(1L, "SUPERADMIN");
    private final User admin = Fixtures.user(2L, "ADMIN");
    private final User otherAdmin = Fixtures.user(3L, "ADMIN");
    private final User user = Fixtures.user(7L, "USER");

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        service = new ModerationService(sanctionRepository, userRepository, notificationService,
                loginHistoryRepository, bannedIpRepository, emailService, countdownService, auditService, clock);
    }

    private void given(User... users) {
        for (User u : users) lenient().when(userRepository.findById(u.getId())).thenReturn(Optional.of(u));
    }

    private UserSanction savedSanction() {
        ArgumentCaptor<UserSanction> captor = ArgumentCaptor.forClass(UserSanction.class);
        verify(sanctionRepository).save(captor.capture());
        return captor.getValue();
    }

    private static UserSanction sanction(SanctionType type, LocalDateTime expiresAt) {
        return new UserSanction(7L, type, "hakaret", 2L, NOW.minusHours(1), expiresAt);
    }

    @Nested
    @DisplayName("apply()")
    class Apply {

        @BeforeEach
        void echoSave() {
            lenient().when(sanctionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        }

        @Test
        @DisplayName("süreli timeout: bitiş = şimdi + süre, kullanıcıya bitiş tarihli bildirim gider")
        void timedTimeoutComputesExpiry() {
            given(admin, user);

            service.apply(2L, 7L, SanctionType.TIMEOUT, "Hakaret içeren mesaj", 60);

            UserSanction s = savedSanction();
            assertThat(s.getType()).isEqualTo(SanctionType.TIMEOUT);
            assertThat(s.getExpiresAt()).isEqualTo(NOW.plusHours(1));
            assertThat(s.getCreatedBy()).isEqualTo(2L);
            verify(notificationService).create(eq(7L), eq("MODERATION_RESTRICTION"), eq("Susturuldun"),
                    argThat(m -> m.contains("08.10.2026 21:00") && m.contains("Hakaret içeren mesaj")), any());
        }

        @Test
        @DisplayName("süre verilmezse yaptırım süresizdir")
        void missingDurationMeansPermanent() {
            given(admin, user);

            service.apply(2L, 7L, SanctionType.BAN, null, null);

            assertThat(savedSanction().getExpiresAt()).isNull();
            verify(notificationService).create(eq(7L), anyString(), anyString(), contains("süresiz"), any());
        }

        @Test
        @DisplayName("ban: kullanıcıya sebep ve yöneticinin mesajıyla e-posta gider")
        void banSendsEmailWithReasonAndMessage() {
            given(admin, user);

            service.apply(2L, 7L, SanctionType.BAN, "Hakaret", 1440, "  Lütfen kurallarımızı okuyun.  ");

            assertThat(savedSanction().getUserMessage()).isEqualTo("Lütfen kurallarımızı okuyun.");
            verify(emailService).sendBanEmail(eq(user.getEmail()), eq(user.getDisplayName()), eq(false),
                    eq("Hakaret"), eq("Lütfen kurallarımızı okuyun."), eq(NOW.plusDays(1)), any(), any());
        }

        @Test
        @DisplayName("ban kaldırılınca yöneticinin mesajıyla 'hesabınız aktif edildi' e-postası gider")
        void liftingBanSendsEmailWithMessage() {
            given(admin, user);
            UserSanction ban = sanction(SanctionType.BAN, null);
            ban.setId(40L);
            when(sanctionRepository.findById(40L)).thenReturn(Optional.of(ban));

            service.revoke(2L, 40L, " İtirazın kabul edildi, tekrar hoş geldin. ");

            assertThat(ban.getRevokeMessage()).isEqualTo("İtirazın kabul edildi, tekrar hoş geldin.");
            verify(emailService).sendBanLiftedEmail(user.getEmail(), user.getDisplayName(),
                    "İtirazın kabul edildi, tekrar hoş geldin.");
        }

        @Test
        @DisplayName("ban olmayan yaptırımda e-posta gitmez (bildirim yeterli)")
        void nonBanSendsNoEmail() {
            given(admin, user);

            service.apply(2L, 7L, SanctionType.TIMEOUT, "Spam", 60);

            verifyNoInteractions(emailService);
        }

        @Test
        @DisplayName("uyarı yalnızca bildirimdir: süresi yok, mesajı zorunlu")
        void warningNeedsAMessageAndHasNoExpiry() {
            given(admin, user);

            assertThatThrownBy(() -> service.apply(2L, 7L, SanctionType.WARNING, " ", null))
                    .hasMessageContaining("Uyarı mesajı");
            verify(sanctionRepository, never()).save(any());

            service.apply(2L, 7L, SanctionType.WARNING, "Lütfen dilinize dikkat edin", 60);
            UserSanction s = savedSanction();
            assertThat(s.getExpiresAt()).isNull();
            assertThat(s.isActiveAt(NOW)).isFalse();
            verify(notificationService).create(7L, "MODERATION_WARNING", "Yöneticiden uyarı",
                    "Lütfen dilinize dikkat edin", null);
        }

        @Test
        @DisplayName("süre 1 dakika ile 1.000.000 gün arasında olmalı; 165.655 gün gibi çok uzun süre kabul edilir")
        void durationIsBounded() {
            lenient().when(sanctionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            given(admin, user);
            service.apply(2L, 7L, SanctionType.BAN, null, 165_655 * 24 * 60);
            assertThat(savedSanction().getExpiresAt()).isEqualTo(NOW.plusDays(165_655));
            clearInvocations(sanctionRepository, notificationService);

            assertThatThrownBy(() -> service.apply(2L, 7L, SanctionType.TIMEOUT, null, 0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.apply(2L, 7L, SanctionType.TIMEOUT, null, ModerationService.MAX_DURATION_MINUTES + 1))
                    .isInstanceOf(IllegalArgumentException.class);
            verify(sanctionRepository, never()).save(any());
            verify(notificationService, never()).create(any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("kişi kendine yaptırım uygulayamaz")
        void cannotSanctionSelf() {
            given(admin);

            assertThatThrownBy(() -> service.apply(2L, 2L, SanctionType.TIMEOUT, null, 60))
                    .isInstanceOf(ForbiddenException.class);
            verify(sanctionRepository, never()).save(any());
        }

        @Test
        @DisplayName("site yöneticisine kimse yaptırım uygulayamaz")
        void superadminIsUntouchable() {
            given(admin, superadmin, Fixtures.user(4L, "SUPERADMIN"));

            assertThatThrownBy(() -> service.apply(2L, 1L, SanctionType.BAN, null, null))
                    .isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.apply(4L, 1L, SanctionType.BAN, null, null))
                    .isInstanceOf(ForbiddenException.class);
            verify(sanctionRepository, never()).save(any());
        }

        @Test
        @DisplayName("admine yalnızca site yöneticisi yaptırım uygulayabilir")
        void onlySuperadminCanSanctionAdmins() {
            given(superadmin, admin, otherAdmin);

            assertThatThrownBy(() -> service.apply(2L, 3L, SanctionType.COMMENT_BAN, null, 60))
                    .isInstanceOf(ForbiddenException.class);
            verify(sanctionRepository, never()).save(any());

            service.apply(1L, 3L, SanctionType.COMMENT_BAN, null, 60);
            assertThat(savedSanction().getUserId()).isEqualTo(3L);
        }
    }

    @Nested
    @DisplayName("yorum / mesaj kuralları")
    class Rules {

        @Test
        @DisplayName("yorum yasağı veya timeout yorumu kapatır, mesaj bitiş tarihini söyler")
        void commentBlockedWithExpiry() {
            when(sanctionRepository.findActive(eq(7L), argThat(t -> t.contains("COMMENT_BAN") && t.contains("TIMEOUT")
                    && !t.contains("MESSAGE_BAN")), eq(NOW)))
                    .thenReturn(List.of(sanction(SanctionType.COMMENT_BAN, NOW.plusDays(1))));

            assertThatThrownBy(() -> service.requireCanComment(7L))
                    .isInstanceOf(ForbiddenException.class)
                    .hasMessageContaining("09.10.2026 20:00")
                    .hasMessageContaining("yorum yapamazsın");
        }

        @Test
        @DisplayName("mesaj yasağı veya timeout mesajı kapatır; süresiz timeout 'süresiz' yazar")
        void messageBlockedByPermanentTimeout() {
            when(sanctionRepository.findActive(eq(7L), argThat(t -> t.contains("MESSAGE_BAN") && t.contains("TIMEOUT")
                    && !t.contains("COMMENT_BAN")), eq(NOW)))
                    .thenReturn(List.of(sanction(SanctionType.TIMEOUT, null)));

            assertThatThrownBy(() -> service.requireCanMessage(7L))
                    .isInstanceOf(ForbiddenException.class)
                    .hasMessageContaining("Susturulduğun için süresiz olarak mesaj gönderemezsin");
        }

        @Test
        @DisplayName("aktif yaptırım yoksa geçer")
        void noSanctionPasses() {
            when(sanctionRepository.findActive(anyLong(), anyCollection(), any())).thenReturn(List.of());

            service.requireCanComment(7L);
            service.requireCanMessage(7L);
        }

        @Test
        @DisplayName("ban mesajı bitiş tarihini ve sebebi içerir")
        void banMessageHasExpiryAndReason() {
            when(sanctionRepository.findActive(eq(7L), eq(List.of("BAN", "IP_BAN")), eq(NOW)))
                    .thenReturn(List.of(sanction(SanctionType.BAN, NOW.plusDays(3))));

            assertThat(service.banMessage(7L)).contains("Hesabınız 11.10.2026 20:00 tarihine kadar yasaklandı. Sebep: hakaret");
        }

        @Test
        @DisplayName("süresi dolmuş ya da kaldırılmış yaptırım aktif sayılmaz")
        void expiredOrRevokedIsInactive() {
            UserSanction expired = sanction(SanctionType.TIMEOUT, NOW.minusMinutes(1));
            UserSanction revoked = sanction(SanctionType.TIMEOUT, null);
            revoked.revoke(2L, NOW.minusMinutes(5));

            assertThat(expired.isActiveAt(NOW)).isFalse();
            assertThat(revoked.isActiveAt(NOW)).isFalse();
            assertThat(sanction(SanctionType.TIMEOUT, NOW.plusMinutes(1)).isActiveAt(NOW)).isTrue();
        }
    }

    @Nested
    @DisplayName("revoke() / overview()")
    class Revoke {

        @Test
        @DisplayName("aktif yaptırım kaldırılır, kullanıcıya bildirilir")
        void revokeLiftsAndNotifies() {
            UserSanction s = sanction(SanctionType.MESSAGE_BAN, null);
            s.setId(50L);
            when(sanctionRepository.findById(50L)).thenReturn(Optional.of(s));
            given(admin, user);

            service.revoke(2L, 50L);

            assertThat(s.getRevokedAt()).isEqualTo(NOW);
            assertThat(s.getRevokedBy()).isEqualTo(2L);
            verify(sanctionRepository).save(s);
            verify(notificationService).create(eq(7L), eq("MODERATION_LIFTED"), contains("Mesaj yasağı"), anyString(), eq(50L));
        }

        @Test
        @DisplayName("bir adminin yaptırımını sıradan admin kaldıramaz")
        void adminCannotLiftSanctionOnAnotherAdmin() {
            UserSanction s = new UserSanction(3L, SanctionType.TIMEOUT, null, 1L, NOW.minusHours(1), null);
            when(sanctionRepository.findById(50L)).thenReturn(Optional.of(s));
            given(admin, otherAdmin);

            assertThatThrownBy(() -> service.revoke(2L, 50L)).isInstanceOf(ForbiddenException.class);
            assertThat(s.getRevokedAt()).isNull();
        }

        @Test
        @DisplayName("profil özeti: site yöneticisinin profilinde yaptırım düğmeleri kapalıdır")
        void overviewTellsWhetherCallerCanModerate() {
            given(admin, user, superadmin);
            when(sanctionRepository.findByUserIdOrderByCreatedAtDesc(anyLong()))
                    .thenReturn(List.of(sanction(SanctionType.BAN, NOW.plusDays(1))));

            ModerationService.ModerationOverview ofUser = service.overview(2L, 7L);
            assertThat(ofUser.canModerate()).isTrue();
            assertThat(ofUser.banned()).isTrue();
            assertThat(ofUser.sanctions()).hasSize(1);

            assertThat(service.overview(2L, 1L).canModerate()).isFalse();
        }
    }

    @Nested
    @DisplayName("IP banı")
    class IpBan {

        @BeforeEach
        void echoSave() {
            lenient().when(sanctionRepository.save(any())).thenAnswer(inv -> {
                UserSanction s = inv.getArgument(0);
                s.setId(99L);
                return s;
            });
        }

        @Test
        @DisplayName("kullanıcının giriş yaptığı tüm IP'ler yasaklanır; süre verilse de süresizdir")
        void bansEveryLoginIpPermanently() {
            given(admin, user);
            when(loginHistoryRepository.findDistinctIpsByUserId(7L)).thenReturn(List.of("1.2.3.4", "5.6.7.8"));

            ModerationService.SanctionDto dto = service.apply(2L, 7L, SanctionType.IP_BAN, "Çoklu hesap", 60);

            assertThat(savedSanction().getExpiresAt()).isNull();
            ArgumentCaptor<BannedIp> ips = ArgumentCaptor.forClass(BannedIp.class);
            verify(bannedIpRepository, times(2)).save(ips.capture());
            assertThat(ips.getAllValues()).extracting(BannedIp::getIpAddress).containsExactly("1.2.3.4", "5.6.7.8");
            assertThat(ips.getAllValues()).extracting(BannedIp::getSanctionId).containsOnly(99L);
            assertThat(dto.ips()).containsExactly("1.2.3.4", "5.6.7.8");
            verify(notificationService).create(eq(7L), anyString(), eq("Hesabın yasaklandı"), contains("süresiz"), any());
        }

        @Test
        @DisplayName("hiç giriş IP'si yoksa reddedilir, hiçbir şey kaydedilmez")
        void rejectedWithoutKnownIps() {
            given(admin, user);
            when(loginHistoryRepository.findDistinctIpsByUserId(7L)).thenReturn(List.of());

            assertThatThrownBy(() -> service.apply(2L, 7L, SanctionType.IP_BAN, null, null))
                    .hasMessageContaining("hesap banı");
            verify(sanctionRepository, never()).save(any());
            verifyNoInteractions(bannedIpRepository);
        }

        @Test
        @DisplayName("yasaklı IP'den yalnız admin olmayan hesap engellenir (yerelde admin dışarıda kalmasın)")
        void staffIsExemptFromIpBan() {
            lenient().when(sanctionRepository.isIpBanned("127.0.0.1")).thenReturn(true);

            assertThat(service.isBlockedByIp(user, "127.0.0.1")).isTrue();
            assertThat(service.isBlockedByIp(admin, "127.0.0.1")).isFalse();
            assertThat(service.isBlockedByIp(superadmin, "127.0.0.1")).isFalse();
            assertThat(service.isBlockedByIp(user, null)).isFalse();
        }

        @Test
        @DisplayName("yasaklı IP'den yeni hesap açılamaz")
        void registrationFromBannedIpIsRejected() {
            when(sanctionRepository.isIpBanned("1.2.3.4")).thenReturn(true);

            assertThatThrownBy(() -> service.requireCanRegisterFrom("1.2.3.4"))
                    .isInstanceOf(ForbiddenException.class)
                    .hasMessageContaining("yeni hesap");
            service.requireCanRegisterFrom("9.9.9.9");
        }

        @Test
        @DisplayName("girişteki ban mesajı IP banını da kapsar")
        void banMessageIncludesIpBan() {
            when(sanctionRepository.findActive(eq(7L), argThat(t -> t.contains("IP_BAN") && t.contains("BAN")), any()))
                    .thenReturn(List.of(sanction(SanctionType.IP_BAN, null)));

            assertThat(service.banMessage(7L)).hasValueSatisfying(m -> assertThat(m).contains("süresiz olarak yasaklandı"));
        }
    }
}
