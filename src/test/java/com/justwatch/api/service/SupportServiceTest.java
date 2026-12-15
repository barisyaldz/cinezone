package com.justwatch.api.service;

import com.justwatch.api.model.*;
import com.justwatch.api.repository.SupportTicketMessageRepository;
import com.justwatch.api.repository.SupportTicketRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.UserSanctionRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Destek yönlendirmesi: talep yalnızca kategoriye bakan ekip unvanını taşıyanlara
 * bildirilir (herkese değil); kimse bakmıyorsa site yöneticisine düşer. Site yöneticisi
 * her şeyi görebilir, admin yalnızca unvanlarının kategorilerini. Kimse kendi talebi
 * için bildirim almaz.
 *
 * Kurgu: 1 = site yöneticisi (unvanı yok), 2 = Ödeme Ekibi admini, 3 = İçerik Ekibi admini,
 * 10 = normal kullanıcı.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SupportServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private SupportTicketRepository ticketRepository;
    @Mock private SupportTicketMessageRepository messageRepository;
    @Mock private StaffRoleService staffRoleService;
    @Mock private NotificationService notificationService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private UserSanctionRepository sanctionRepository;
    @Mock private EmailService emailService;
    @Mock private LoginThrottleService loginThrottleService;
    @Mock private AuditService auditService;
    @InjectMocks private SupportService supportService;

    private final User superAdmin = Fixtures.user(1L, "SUPERADMIN");
    private final User paymentAdmin = Fixtures.user(2L, "ADMIN");
    private final User contentAdmin = Fixtures.user(3L, "ADMIN");
    private final User customer = Fixtures.user(10L, "USER");

    private void givenTeam() {
        when(userRepository.findIdsByRoleIn(List.of("SUPERADMIN"))).thenReturn(List.of(1L));
        when(userRepository.findIdsByRoleIn(List.of("ADMIN"))).thenReturn(List.of(2L, 3L));
        when(staffRoleService.userIdsCovering(any())).thenReturn(Set.of());
        when(staffRoleService.userIdsCovering(SupportCategory.PAYMENT)).thenReturn(Set.of(2L));
        when(staffRoleService.userIdsCovering(SupportCategory.CONTENT)).thenReturn(Set.of(3L));
        when(staffRoleService.categoriesOf(paymentAdmin)).thenReturn(EnumSet.of(SupportCategory.PAYMENT));
        when(staffRoleService.categoriesOf(contentAdmin)).thenReturn(EnumSet.of(SupportCategory.CONTENT));
        when(staffRoleService.teamLabel(anyLong(), any())).thenReturn(Optional.empty());
        for (User u : List.of(superAdmin, paymentAdmin, contentAdmin, customer)) {
            when(userRepository.findById(u.getId())).thenReturn(Optional.of(u));
        }
        when(ticketRepository.save(any())).thenAnswer(inv -> {
            SupportTicket t = inv.getArgument(0);
            if (t.getId() == null) t.setId(100L);
            return t;
        });
        when(messageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private SupportTicket ticket(Long ownerId, SupportCategory category) {
        SupportTicket t = new SupportTicket();
        t.setId(100L);
        t.setUserId(ownerId);
        t.setCategory(category);
        t.setSubject("Ödeme alınmadı");
        t.setStatus(SupportStatus.OPEN);
        return t;
    }

    @Nested
    @DisplayName("yeni talep bildirimi")
    class Routing {

        @Test
        @DisplayName("ödeme talebi yalnız Ödeme Ekibi'ne gider; unvanı olmayan site yöneticisine ve İçerik Ekibi'ne gitmez")
        void paymentTicketGoesOnlyToPaymentTeam() {
            givenTeam();

            supportService.createTicket(10L, SupportCategory.PAYMENT, "Ödeme alınmadı", "Kartımdan para çekildi ama...");

            verify(notificationService).create(eq(2L), eq("SUPPORT"), anyString(), anyString(), eq(100L), eq("/admin/support/100"));
            verify(notificationService, never()).create(eq(1L), anyString(), anyString(), anyString(), any(), anyString());
            verify(notificationService, never()).create(eq(3L), anyString(), anyString(), anyString(), any(), anyString());
            verify(notificationService, never()).create(eq(10L), anyString(), anyString(), anyString(), any(), anyString());
        }

        @Test
        @DisplayName("admin kendi açtığı talep için kendine bildirim almaz; başka bakan yoksa site yöneticisine düşer")
        void adminDoesNotNotifyHimself() {
            givenTeam();

            supportService.createTicket(2L, SupportCategory.PAYMENT, "Benim ödemem", "Kendi hesabımda sorun var...");

            verify(notificationService).create(eq(1L), anyString(), anyString(), anyString(), any(), anyString());
            verify(notificationService, never()).create(eq(2L), anyString(), anyString(), anyString(), any(), anyString());
        }

        @Test
        @DisplayName("kategoriye bakan unvan yoksa talep site yöneticisine düşer")
        void unownedCategoryFallsBackToSuperAdmin() {
            givenTeam();

            assertThat(supportService.handlerIds(SupportCategory.OTHER, 10L)).containsExactly(1L);
        }

        @Test
        @DisplayName("site yöneticisinin kendi talebine de kimse bakmıyorsa tüm adminlere düşer")
        void fallsBackToAllAdmins() {
            givenTeam();

            List<Long> ids = supportService.handlerIds(SupportCategory.OTHER, 1L);

            assertThat(ids).containsExactlyInAnyOrder(2L, 3L);
        }

        @Test
        @DisplayName("site yöneticisi de unvan taşıyabilir: Moderasyon Ekibi'ndeyse ban itirazları ona gider")
        void superAdminWithRoleReceivesItsCategory() {
            givenTeam();
            when(staffRoleService.userIdsCovering(SupportCategory.BAN_APPEAL)).thenReturn(Set.of(1L));

            assertThat(supportService.handlerIds(SupportCategory.BAN_APPEAL, 10L)).containsExactly(1L);
        }

        @Test
        @DisplayName("rolü düşürülen eski ekip üyesinin unvanı yönlendirmede sayılmaz")
        void demotedAdminIsIgnored() {
            givenTeam();
            when(staffRoleService.userIdsCovering(SupportCategory.PAYMENT)).thenReturn(Set.of(2L, 99L));

            assertThat(supportService.handlerIds(SupportCategory.PAYMENT, 10L)).containsExactly(2L);
        }
    }

    @Nested
    @DisplayName("ekip yetkisi")
    class StaffAccess {

        @Test
        @DisplayName("admin unvanının bakmadığı kategorideki talebi açamaz")
        void adminCannotOpenOtherCategory() {
            givenTeam();
            when(ticketRepository.findById(100L)).thenReturn(Optional.of(ticket(10L, SupportCategory.PAYMENT)));

            assertThatThrownBy(() -> supportService.staffTicket(3L, 100L))
                    .hasMessageContaining("ekip unvanınız yok");
        }

        @Test
        @DisplayName("kimse kendi talebini ekip olarak yanıtlayamaz")
        void cannotAnswerOwnTicket() {
            givenTeam();
            when(ticketRepository.findById(100L)).thenReturn(Optional.of(ticket(1L, SupportCategory.PAYMENT)));

            assertThatThrownBy(() -> supportService.staffReply(1L, 100L, "kendime yanıt"))
                    .hasMessageContaining("Kendi açtığınız");
        }

        @Test
        @DisplayName("ekip yanıtı: durum Yanıtlandı olur, yanıtlayan sorumlu olur, kullanıcıya bildirim gider")
        void staffReplyAssignsAndNotifies() {
            givenTeam();
            SupportTicket t = ticket(10L, SupportCategory.PAYMENT);
            when(ticketRepository.findById(100L)).thenReturn(Optional.of(t));

            supportService.staffReply(2L, 100L, "İadeniz başlatıldı.");

            assertThat(t.getStatus()).isEqualTo(SupportStatus.ANSWERED);
            assertThat(t.getAssignedStaffId()).isEqualTo(2L);
            assertThat(t.isUserUnread()).isTrue();
            verify(notificationService).create(eq(10L), eq("SUPPORT_REPLY"), anyString(), anyString(), eq(100L), eq("/support/100"));
            // Banlı değil, ban itirazı değil: e-posta gerekmez.
            verifyNoInteractions(emailService);
        }

        @Test
        @DisplayName("ban itirazına verilen yanıt e-postayla da gider (kullanıcı siteye giremiyor)")
        void banAppealReplyIsEmailed() {
            givenTeam();
            when(staffRoleService.categoriesOf(paymentAdmin)).thenReturn(EnumSet.of(SupportCategory.BAN_APPEAL));
            SupportTicket t = ticket(10L, SupportCategory.BAN_APPEAL);
            when(ticketRepository.findById(100L)).thenReturn(Optional.of(t));

            supportService.staffReply(2L, 100L, "İtirazınız incelendi, ban kaldırıldı.");

            verify(emailService).sendSupportReplyEmail(eq(customer.getEmail()), anyString(), eq(100L), anyString(),
                    eq("İtirazınız incelendi, ban kaldırıldı."));
        }

        @Test
        @DisplayName("kullanıcı cevabı yalnızca sorumlu admine bildirilir")
        void userReplyGoesToAssignedStaffOnly() {
            givenTeam();
            SupportTicket t = ticket(10L, SupportCategory.PAYMENT);
            t.setAssignedStaffId(2L);
            t.setStatus(SupportStatus.ANSWERED);
            when(ticketRepository.findById(100L)).thenReturn(Optional.of(t));

            supportService.userReply(10L, 100L, "Teşekkürler, bir sorum daha var");

            assertThat(t.getStatus()).isEqualTo(SupportStatus.OPEN);
            verify(notificationService).create(eq(2L), anyString(), anyString(), anyString(), any(), anyString());
            verify(notificationService, never()).create(eq(1L), anyString(), anyString(), anyString(), any(), anyString());
        }

        @Test
        @DisplayName("kapatılmış talebe mesaj yazılamaz")
        void closedTicketRejectsReplies() {
            givenTeam();
            SupportTicket t = ticket(10L, SupportCategory.PAYMENT);
            t.setStatus(SupportStatus.CLOSED);
            when(ticketRepository.findById(100L)).thenReturn(Optional.of(t));

            assertThatThrownBy(() -> supportService.userReply(10L, 100L, "hala bekliyorum"))
                    .hasMessageContaining("kapatıldı");
        }

        @Test
        @DisplayName("başkasının talebi kullanıcıya bulunamadı olarak görünür")
        void otherUsersTicketIsHidden() {
            when(ticketRepository.findById(100L)).thenReturn(Optional.of(ticket(11L, SupportCategory.PAYMENT)));

            assertThatThrownBy(() -> supportService.myTicket(10L, 100L))
                    .hasMessageContaining("bulunamadı");
        }
    }

    @Nested
    @DisplayName("giriş sayfasından talep (e-posta + şifre)")
    class GuestTicket {

        @Test
        @DisplayName("doğru şifreyle banlı kullanıcı da itiraz açabilir; talep Moderasyon Ekibi'ne gider")
        void bannedUserCanAppealWithCredentials() {
            givenTeam();
            when(staffRoleService.userIdsCovering(SupportCategory.BAN_APPEAL)).thenReturn(Set.of(3L));
            when(userRepository.findByEmail(customer.getEmail())).thenReturn(Optional.of(customer));
            when(passwordEncoder.matches("dogru-sifre", customer.getPassword())).thenReturn(true);

            supportService.createTicketWithCredentials(customer.getEmail(), "dogru-sifre", SupportCategory.BAN_APPEAL,
                    "Banıma itiraz", "Yanlışlıkla banlandığımı düşünüyorum.", "1.2.3.4");

            verify(ticketRepository, atLeastOnce()).save(argThat(t -> t.getUserId().equals(10L)));
            verify(notificationService).create(eq(3L), eq("SUPPORT"), anyString(), anyString(), eq(100L), anyString());
        }

        @Test
        @DisplayName("yanlış şifreyle talep açılmaz, hangi alanın yanlış olduğu söylenmez")
        void wrongPasswordIsRejected() {
            givenTeam();
            when(userRepository.findByEmail(customer.getEmail())).thenReturn(Optional.of(customer));
            when(passwordEncoder.matches(anyString(), any())).thenReturn(false);

            assertThatThrownBy(() -> supportService.createTicketWithCredentials(customer.getEmail(), "yanlis",
                    SupportCategory.BAN_APPEAL, "Banıma itiraz", "Yanlışlıkla banlandığımı düşünüyorum.", "1.2.3.4"))
                    .hasMessage("E-posta adresi veya şifre hatalı.");
            verify(ticketRepository, never()).save(any());
        }

        @Test
        @DisplayName("giriş denemesi sınırı burada da geçerli: sınır dolduysa şifreye hiç bakılmaz")
        void passwordGuessingIsThrottled() {
            givenTeam();
            doThrow(new com.justwatch.api.exception.TooManyRequestsException("sınır"))
                    .when(loginThrottleService).registerAttempt(customer.getEmail(), "1.2.3.4");

            assertThatThrownBy(() -> supportService.createTicketWithCredentials(customer.getEmail(), "x",
                    SupportCategory.BAN_APPEAL, "Banıma itiraz", "Yanlışlıkla banlandığımı düşünüyorum.", "1.2.3.4"))
                    .isInstanceOf(com.justwatch.api.exception.TooManyRequestsException.class);
            verifyNoInteractions(passwordEncoder);
        }

        @Test
        @DisplayName("aynı konuda açık talep varken yenisi açılmaz")
        void onlyOneOpenTicketPerCategory() {
            givenTeam();
            when(userRepository.findByEmail(customer.getEmail())).thenReturn(Optional.of(customer));
            when(passwordEncoder.matches(anyString(), any())).thenReturn(true);
            when(ticketRepository.existsByUserIdAndCategoryAndStatusNot(10L, SupportCategory.BAN_APPEAL, SupportStatus.CLOSED))
                    .thenReturn(true);

            assertThatThrownBy(() -> supportService.createTicketWithCredentials(customer.getEmail(), "x",
                    SupportCategory.BAN_APPEAL, "Banıma itiraz", "Yanlışlıkla banlandığımı düşünüyorum.", "1.2.3.4"))
                    .hasMessageContaining("zaten açık");
            verify(ticketRepository, never()).save(any());
        }
    }
}

