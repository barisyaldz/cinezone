package com.justwatch.api.service;

import com.justwatch.api.dto.AuthResponseDto;
import com.justwatch.api.dto.LoginRequestDto;
import com.justwatch.api.dto.RegisterRequestDto;
import com.justwatch.api.exception.TooManyRequestsException;
import com.justwatch.api.exception.VerificationLockedException;
import com.justwatch.api.model.EmailVerificationToken;
import com.justwatch.api.model.PasswordResetToken;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.EmailVerificationTokenRepository;
import com.justwatch.api.repository.PasswordResetTokenRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.security.JWTUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Kimlik doğrulama akışı.
 *
 * Buradaki her senaryo gerçek bir saldırı ya da destek talebine karşılık gelir:
 * var olmayan hesap, yanlış şifre, doğrulanmamış hesap, kapatılmış hesap.
 */
@ExtendWith(MockitoExtension.class)
class UserServiceAuthTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JWTUtil jwtUtil;
    @Mock private EmailVerificationTokenRepository emailVerificationTokenRepository;
    @Mock private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock private EmailService emailService;
    @Mock private VerificationThrottleService throttleService;
    @Mock private LoginNotificationService loginNotificationService;

    @Mock private PasswordHistoryService passwordHistoryService;
    @Mock private ModerationService moderationService;
    @Mock private LoginThrottleService loginThrottleService;
    @Mock private AuditService auditService;
    @Mock private LoginChallengeService loginChallengeService;
    @InjectMocks private UserService userService;

    private static final String EMAIL = "ada@test.local";
    private static final String RAW_PASSWORD = "correct-horse";
    private static final String HASH = "$2a$10$hash";

    private static User enabledUser() {
        User u = new User();
        u.setId(7L);
        u.setEmail(EMAIL);
        u.setPassword(HASH);
        u.setDisplayName("Ada");
        u.setRole("USER");
        u.setEnabled(true);
        return u;
    }

    private static LoginRequestDto login(String password) {
        LoginRequestDto dto = new LoginRequestDto();
        dto.setEmail(EMAIL);
        dto.setPassword(password);
        return dto;
    }

    // -------------------------------------------------------------------- login

    @Test
    @DisplayName("var olmayan hesap: nötr mesaj (hesap sayımını engeller)")
    void unknownAccountGivesNeutralMessage() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.authenticateUser(login(RAW_PASSWORD), null, null))
                .hasMessage("E-posta adresi veya şifre hatalı.");
    }

    @Test
    @DisplayName("yanlış şifre: var olmayan hesapla AYNI mesaj")
    void wrongPasswordGivesTheSameNeutralMessage() {
        User user = enabledUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("yanlis", HASH)).thenReturn(false);

        assertThatThrownBy(() -> userService.authenticateUser(login("yanlis"), null, null))
                .hasMessage("E-posta adresi veya şifre hatalı.");
        verify(loginThrottleService, never()).registerSuccess(any(), any());
    }

    @Test
    @DisplayName("KABA KUVVET: deneme sınırı dolduysa şifreye hiç bakılmaz")
    void throttledLoginNeverChecksPassword() {
        doThrow(new TooManyRequestsException("sınır")).when(loginThrottleService).registerAttempt(EMAIL, "1.2.3.4");

        assertThatThrownBy(() -> userService.authenticateUser(login(RAW_PASSWORD), "1.2.3.4", null))
                .isInstanceOf(TooManyRequestsException.class);
        verifyNoInteractions(userRepository, passwordEncoder, jwtUtil);
    }

    @Test
    @DisplayName("doğrulanmamış hesap giriş yapamaz ve neden olduğunu öğrenir")
    void unverifiedAccountIsRejectedWithReason() {
        User user = enabledUser();
        user.setEnabled(false);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(RAW_PASSWORD, HASH)).thenReturn(true);
        when(emailVerificationTokenRepository.existsByUserAndUsed(user, false)).thenReturn(true);

        assertThatThrownBy(() -> userService.authenticateUser(login(RAW_PASSWORD), null, null))
                .hasMessageContaining("Email adresi doğrulanmadı");

        verify(jwtUtil, never()).createToken(any(), anyBoolean());
    }

    @Test
    @DisplayName("yönetici tarafından kapatılan hesap giriş yapamaz")
    void disabledAccountIsRejected() {
        User user = enabledUser();
        user.setEnabled(false);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(RAW_PASSWORD, HASH)).thenReturn(true);
        when(emailVerificationTokenRepository.existsByUserAndUsed(user, false)).thenReturn(false);

        assertThatThrownBy(() -> userService.authenticateUser(login(RAW_PASSWORD), null, null))
                .hasMessageContaining("devre dışı");

        verify(jwtUtil, never()).createToken(any(), anyBoolean());
    }

    @Test
    @DisplayName("başarılı girişte token üretilir ve giriş bildirimi tetiklenir")
    void successfulLoginIssuesTokenAndRecordsLogin() {
        User user = enabledUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(RAW_PASSWORD, HASH)).thenReturn(true);
        when(jwtUtil.createToken(user, false)).thenReturn("jwt-token");

        AuthResponseDto response = userService.authenticateUser(login(RAW_PASSWORD), "1.2.3.4", "JUnit");

        assertThat(response.getToken()).isEqualTo("jwt-token");
        assertThat(response.getEmail()).isEqualTo(EMAIL);
        assertThat(response.getRole()).isEqualTo("USER");
        verify(loginNotificationService).recordLogin(user, "1.2.3.4", "JUnit");
        verify(loginThrottleService).registerSuccess(EMAIL, "1.2.3.4");
    }

    @Test
    @DisplayName("BAN: yasaklı kullanıcı doğru şifreyle de giriş yapamaz, token üretilmez")
    void bannedUserCannotLogIn() {
        User user = enabledUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(RAW_PASSWORD, HASH)).thenReturn(true);
        when(moderationService.banMessage(user.getId()))
                .thenReturn(Optional.of("Hesabınız süresiz olarak yasaklandı."));

        assertThatThrownBy(() -> userService.authenticateUser(login(RAW_PASSWORD), "1.2.3.4", "JUnit"))
                .isInstanceOf(com.justwatch.api.exception.ForbiddenException.class)
                .hasMessageContaining("yasaklandı");

        verify(jwtUtil, never()).createToken(any(), anyBoolean());
        verifyNoInteractions(loginNotificationService);
    }

    @Test
    @DisplayName("IP BANI: yasaklı IP'den admin olmayan hesap doğru şifreyle de giriş yapamaz")
    void loginFromBannedIpIsRejected() {
        User user = enabledUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(RAW_PASSWORD, HASH)).thenReturn(true);
        when(moderationService.isBlockedByIp(user, "1.2.3.4")).thenReturn(true);

        assertThatThrownBy(() -> userService.authenticateUser(login(RAW_PASSWORD), "1.2.3.4", "JUnit"))
                .isInstanceOf(com.justwatch.api.exception.ForbiddenException.class)
                .hasMessage(ModerationService.IP_BLOCKED_MESSAGE);

        verify(jwtUtil, never()).createToken(any(), anyBoolean());
        verifyNoInteractions(loginNotificationService);
    }

    @Test
    @DisplayName("REGRESYON: admin'in kapattığı hesap 'kodu yeniden gönder' ile kendini yeniden açamaz")
    void disabledAccountCannotReactivateItselfThroughResend() {
        User user = enabledUser();
        user.setEnabled(false);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        // Doğrulanmış hesapta bekleyen (kullanılmamış) kod yoktur.
        when(emailVerificationTokenRepository.existsByUserAndUsed(user, false)).thenReturn(false);

        assertThatThrownBy(() -> userService.resendVerification(EMAIL))
                .isInstanceOf(com.justwatch.api.exception.ForbiddenException.class)
                .hasMessageContaining("devre dışı");

        verify(emailVerificationTokenRepository, never()).deleteAllByUser(any());
        verifyNoInteractions(emailService);
    }

    @Test
    @DisplayName("şifre asla düz metin karşılaştırılmaz, encoder üzerinden gider")
    void passwordIsAlwaysCheckedThroughEncoder() {
        User user = enabledUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(RAW_PASSWORD, HASH)).thenReturn(true);
        when(jwtUtil.createToken(user, false)).thenReturn("t");

        userService.authenticateUser(login(RAW_PASSWORD), null, null);

        verify(passwordEncoder).matches(RAW_PASSWORD, HASH);
    }

    // ------------------------------------------------------------ iki adımlı doğrulama

    private static User admin() {
        User u = enabledUser();
        u.setRole("ADMIN");
        return u;
    }

    @Test
    @DisplayName("İKİ ADIM: yönetici doğru şifreyle token ALMAZ, e-postaya kod gider")
    void adminPasswordAloneGivesNoToken() {
        User admin = admin();
        var challenge = new AuthResponseDto.TwoFactorChallenge("anahtar", "ad•••@test.local", 300, 60);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(admin));
        when(passwordEncoder.matches(RAW_PASSWORD, HASH)).thenReturn(true);
        when(loginChallengeService.start(admin)).thenReturn(challenge);

        AuthResponseDto response = userService.authenticateUser(login(RAW_PASSWORD), "1.2.3.4", "JUnit");

        assertThat(response.getToken()).isNull();
        assertThat(response.getTwoFactor()).isEqualTo(challenge);
        verify(jwtUtil, never()).createToken(any(), anyBoolean());
        verifyNoInteractions(loginNotificationService, auditService);
    }

    @Test
    @DisplayName("İKİ ADIM: yanlış şifreyle kod gönderilmez (yöneticinin posta kutusu doldurulamaz)")
    void wrongPasswordSendsNoCode() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(admin()));

        assertThatThrownBy(() -> userService.authenticateUser(login("yanlis"), null, null));
        verifyNoInteractions(loginChallengeService);
    }

    @Test
    @DisplayName("İKİ ADIM: doğru kod, ikinci adımı geçmiş token verir ve giriş kayda geçer")
    void correctCodeOpensSession() {
        User admin = admin();
        when(loginChallengeService.verify("anahtar", "123456")).thenReturn(7L);
        when(userRepository.findById(7L)).thenReturn(Optional.of(admin));
        when(jwtUtil.createToken(admin, true)).thenReturn("jwt");

        assertThat(userService.completeTwoFactorLogin("anahtar", "123456", "1.2.3.4", "JUnit").getToken()).isEqualTo("jwt");
        verify(auditService).recordLogin(eq(admin), eq("1.2.3.4"), any(), eq(true));
    }

    @Test
    @DisplayName("İKİ ADIM: kod beklenirken yasaklanan hesap doğru kodla da giremez")
    void bannedWhileWaitingForCode() {
        when(loginChallengeService.verify("anahtar", "123456")).thenReturn(7L);
        when(userRepository.findById(7L)).thenReturn(Optional.of(admin()));
        when(moderationService.banMessage(7L)).thenReturn(Optional.of("yasaklandı"));

        assertThatThrownBy(() -> userService.completeTwoFactorLogin("anahtar", "123456", null, null))
                .isInstanceOf(com.justwatch.api.exception.ForbiddenException.class);
        verify(jwtUtil, never()).createToken(any(), anyBoolean());
    }

    // ----------------------------------------------------------------- register

    private static RegisterRequestDto register() {
        RegisterRequestDto dto = new RegisterRequestDto();
        dto.setEmail(EMAIL);
        dto.setPassword(RAW_PASSWORD);
        dto.setDisplayName("Ada");
        return dto;
    }

    @Test
    @DisplayName("mükerrer e-posta ile kayıt reddedilir")
    void rejectsDuplicateEmail() {
        when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> userService.registerUser(register(), null))
                .hasMessageContaining("zaten kullanımda");

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("mükerrer görünen ad ile kayıt reddedilir")
    void rejectsDuplicateDisplayName() {
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userRepository.existsByDisplayName("Ada")).thenReturn(true);

        assertThatThrownBy(() -> userService.registerUser(register(), null))
                .hasMessageContaining("zaten alınmış");

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("yeni hesap şifresi hash'lenir, USER rolü alır ve DOĞRULANMAMIŞ başlar")
    void newAccountStartsDisabledWithHashedPassword() {
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userRepository.existsByDisplayName("Ada")).thenReturn(false);
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(HASH);

        userService.registerUser(register(), null);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());

        User created = saved.getValue();
        assertThat(created.getPassword()).isEqualTo(HASH).isNotEqualTo(RAW_PASSWORD);
        assertThat(created.getRole()).isEqualTo("USER");
        assertThat(created.getEnabled()).isFalse();
    }

    @Test
    @DisplayName("kayıtta doğrulama kodu üretilir ve gönderim kotasından düşülür")
    void registrationIssuesVerificationCodeAndConsumesQuota() {
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userRepository.existsByDisplayName("Ada")).thenReturn(false);
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(HASH);

        userService.registerUser(register(), null);

        verify(throttleService).registerSend(eq(EMAIL), anyString());
        verify(emailVerificationTokenRepository).save(any(EmailVerificationToken.class));
        verify(emailService).sendVerificationEmail(eq(EMAIL), eq("Ada"), anyString(), anyLong());
    }

    @Test
    @DisplayName("üretilen doğrulama kodu 6 haneli sayıdır")
    void verificationCodeIsSixDigits() {
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userRepository.existsByDisplayName("Ada")).thenReturn(false);
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(HASH);

        userService.registerUser(register(), null);

        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendVerificationEmail(anyString(), anyString(), code.capture(), anyLong());
        assertThat(code.getValue()).matches("\\d{6}");
    }

    // ---------------------------------------------------------------- şifre sıfırlama bekleme süresi

    /**
     * 2026-10-01: Şifre sıfırlandıktan hemen sonra tekrar sıfırlama denemesi
     * sessizce yutuluyordu; kullanıcı neden olmadığını anlamıyordu.
     * Kural: tamamlanmış bir sıfırlamadan sonra 24 saat yeni istek alınmaz
     * ve kullanıcıya sebebi SÖYLENİR (TooManyRequestsException -> HTTP 429).
     */
    private static PasswordResetToken resetToken(User user, LocalDateTime createdAt, LocalDateTime usedAt) {
        PasswordResetToken token = new PasswordResetToken(
                "reset-token", user, createdAt.plusHours(1), "123456", createdAt.plusMinutes(3));
        token.setCreatedAt(createdAt);
        if (usedAt != null) {
            token.setUsed(true);
            token.setUsedAt(usedAt);
        }
        return token;
    }

    @Test
    @DisplayName("son 24 saatte şifre sıfırlanmışsa yeni istek sebebi söylenerek reddedilir")
    void completedResetBlocksNewRequestForTwentyFourHours() {
        User user = enabledUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordResetTokenRepository.findTopByUser_EmailOrderByIdDesc(EMAIL))
                .thenReturn(Optional.of(resetToken(user,
                        LocalDateTime.now().minusHours(2),
                        LocalDateTime.now().minusHours(2))));

        assertThatThrownBy(() -> userService.forgotPassword(EMAIL))
                .isInstanceOf(TooManyRequestsException.class)
                .hasMessageContaining("24 saat");

        verify(emailService, never()).sendPasswordResetCode(anyString(), anyString(), anyString(), anyLong());
        verify(passwordResetTokenRepository, never()).save(any(PasswordResetToken.class));
    }

    @Test
    @DisplayName("24 saat geçtiyse yeni sıfırlama kodu gönderilir")
    void resetIsAllowedAgainAfterTwentyFourHours() {
        User user = enabledUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordResetTokenRepository.findTopByUser_EmailOrderByIdDesc(EMAIL))
                .thenReturn(Optional.of(resetToken(user,
                        LocalDateTime.now().minusHours(25),
                        LocalDateTime.now().minusHours(25))));

        userService.forgotPassword(EMAIL);

        verify(passwordResetTokenRepository).save(any(PasswordResetToken.class));
        verify(emailService).sendPasswordResetCode(eq(EMAIL), eq("Ada"), anyString(), anyLong());
    }

    @Test
    @DisplayName("kodu hiç kullanmamış kullanıcı 24 saatlik beklemeye takılmaz")
    void unusedResetRecordDoesNotTriggerCooldown() {
        User user = enabledUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordResetTokenRepository.findTopByUser_EmailOrderByIdDesc(EMAIL))
                .thenReturn(Optional.of(resetToken(user, LocalDateTime.now().minusMinutes(10), null)));

        userService.forgotPassword(EMAIL);

        verify(emailService).sendPasswordResetCode(eq(EMAIL), eq("Ada"), anyString(), anyLong());
    }

    @Test
    @DisplayName("yönetici hesabı 24 saatlik sıfırlama beklemesinden muaftır")
    void staffAccountsSkipTheTwentyFourHourCooldown() {
        User admin = enabledUser();
        admin.setRole("ADMIN");
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(admin));
        when(passwordResetTokenRepository.findTopByUser_EmailOrderByIdDesc(EMAIL))
                .thenReturn(Optional.of(resetToken(admin,
                        LocalDateTime.now().minusHours(2),
                        LocalDateTime.now().minusHours(2))));

        userService.forgotPassword(EMAIL);

        verify(emailService).sendPasswordResetCode(eq(EMAIL), eq("Ada"), anyString(), anyLong());
    }

    /**
     * Bekleme süresi sunucuda tutulur: farklı sekme/cihazdan gelen istek de aynı
     * kurala tabidir. Eskiden bu durumda nötr 200 dönüyordu; kullanıcı "yeniden
     * gönder"e basıp hiçbir şey olmadığını görüyordu. Artık kalan süre yanıtta.
     */
    @Test
    @DisplayName("kod hâlâ geçerliyken yeni kod istenemez, kalan süre yanıtta döner")
    void resendIsBlockedUntilTheCodeExpires() {
        User user = enabledUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordResetTokenRepository.findTopByUser_EmailOrderByIdDesc(EMAIL))
                .thenReturn(Optional.of(resetToken(user, LocalDateTime.now().minusMinutes(1), null)));

        TooManyRequestsException thrown = catchThrowableOfType(
                () -> userService.forgotPassword(EMAIL), TooManyRequestsException.class);

        assertThat(thrown.getCode()).isEqualTo(TooManyRequestsException.CODE_ALREADY_SENT);
        // Kodun ömrü 3 dakika, kod 1 dakika önce üretildi -> ~120 saniye kaldı.
        assertThat(thrown.getRetryAfterSeconds()).isBetween(110L, 120L);

        verify(emailService, never()).sendPasswordResetCode(anyString(), anyString(), anyString(), anyLong());
        verify(passwordResetTokenRepository, never()).save(any(PasswordResetToken.class));
    }

    @Test
    @DisplayName("kod gönderim kotası dolduysa sebep sessizce yutulmaz")
    void sendQuotaLockIsReportedToTheUser() {
        User user = enabledUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordResetTokenRepository.findTopByUser_EmailOrderByIdDesc(EMAIL))
                .thenReturn(Optional.of(resetToken(user, LocalDateTime.now().minusHours(1), null)));
        doThrow(new VerificationLockedException("kilitli", LocalDateTime.now().plusHours(24), 86400))
                .when(throttleService).registerSend(EMAIL, "PASSWORD_RESET");

        assertThatThrownBy(() -> userService.forgotPassword(EMAIL))
                .isInstanceOf(VerificationLockedException.class);

        verify(emailService, never()).sendPasswordResetCode(anyString(), anyString(), anyString(), anyLong());
    }

    @Test
    @DisplayName("şifre değiştirildiği an kaydedilir (24 saatlik bekleme buradan hesaplanır)")
    void resetPasswordStampsUsedAt() {
        User user = enabledUser();
        PasswordResetToken token = resetToken(user, LocalDateTime.now().minusMinutes(5), null);
        when(passwordResetTokenRepository.findByToken("reset-token")).thenReturn(Optional.of(token));

        userService.resetPassword("reset-token", "yeni-sifre");

        verify(passwordHistoryService).changePassword(user, "yeni-sifre");
        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(passwordResetTokenRepository).save(saved.capture());
        assertThat(saved.getValue().isUsed()).isTrue();
        assertThat(saved.getValue().getUsedAt()).isNotNull();
    }

    @Test
    @DisplayName("eski bir şifreye sıfırlama reddedilir ve kod TÜKETİLMEZ (başka şifre denenebilir)")
    void resetToPreviouslyUsedPasswordKeepsTokenUsable() {
        User user = enabledUser();
        PasswordResetToken token = resetToken(user, LocalDateTime.now().minusMinutes(5), null);
        when(passwordResetTokenRepository.findByToken("reset-token")).thenReturn(Optional.of(token));
        doThrow(new IllegalArgumentException("Bu şifreyi daha önce kullandınız."))
                .when(passwordHistoryService).changePassword(user, "eski-sifre");

        assertThatThrownBy(() -> userService.resetPassword("reset-token", "eski-sifre"))
                .hasMessageContaining("daha önce kullandınız");

        assertThat(token.isUsed()).isFalse();
        verify(passwordResetTokenRepository, never()).save(any());
        verify(userRepository, never()).save(any());
    }
}
