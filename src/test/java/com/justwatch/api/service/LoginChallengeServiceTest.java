package com.justwatch.api.service;

import com.justwatch.api.dto.AuthResponseDto.TwoFactorChallenge;
import com.justwatch.api.exception.InvalidVerificationCodeException;
import com.justwatch.api.exception.TooManyRequestsException;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.LoginChallengeRepository;
import com.justwatch.api.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Yönetici girişinin ikinci adımı, gerçek sorgularla (sınırlar koşullu UPDATE'lerde).
 * Test işlemi açılmaz: servis de üretimde dış işlem olmadan çalışır.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class LoginChallengeServiceTest {

    @Autowired private LoginChallengeRepository repository;
    @Autowired private UserRepository userRepository;

    private final EmailService emailService = mock(EmailService.class);
    private final Clock clock = mock(Clock.class);
    private Instant now = Instant.parse("2026-12-13T10:00:00Z");
    private LoginChallengeService service;
    private User admin;

    @BeforeEach
    void setUp() {
        when(clock.getZone()).thenReturn(ZoneId.systemDefault());
        when(clock.instant()).thenAnswer(i -> now);
        repository.deleteAll();
        userRepository.findByEmail("yonetici@test.local").ifPresent(userRepository::delete);
        User u = new User();
        u.setEmail("yonetici@test.local");
        u.setDisplayName("İki Adımlı Yönetici");
        u.setPassword("x");
        u.setRole("ADMIN");
        u.setEnabled(true);
        admin = userRepository.save(u);
        service = new LoginChallengeService(repository, userRepository, emailService, clock);
    }

    private String lastCode() {
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendLoginCode(any(), any(), code.capture(), anyLong());
        return code.getValue();
    }

    private static String wrong(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    @Test
    @DisplayName("doğru kod girişi açar, aynı kod ikinci kez kullanılamaz")
    void correctCodeWorksOnce() {
        TwoFactorChallenge challenge = service.start(admin);
        String code = lastCode();

        assertThat(service.verify(challenge.challengeToken(), code)).isEqualTo(admin.getId());
        assertThatThrownBy(() -> service.verify(challenge.challengeToken(), code))
                .isInstanceOf(InvalidVerificationCodeException.class);
    }

    @Test
    @DisplayName("KABA KUVVET: 5 hatalı denemeden sonra doğru kod da kabul edilmez")
    void attemptsAreLimited() {
        TwoFactorChallenge challenge = service.start(admin);
        String code = lastCode();
        for (int i = 0; i < LoginChallengeService.MAX_ATTEMPTS; i++) {
            assertThatThrownBy(() -> service.verify(challenge.challengeToken(), wrong(code)))
                    .isInstanceOf(InvalidVerificationCodeException.class);
        }
        assertThatThrownBy(() -> service.verify(challenge.challengeToken(), code))
                .isInstanceOf(InvalidVerificationCodeException.class).hasMessageContaining("Çok fazla hatalı kod");
    }

    @Test
    @DisplayName("yeni kod istemek harcanan deneme hakkını geri vermez")
    void resendDoesNotResetAttempts() {
        TwoFactorChallenge challenge = service.start(admin);
        String first = lastCode();
        for (int i = 0; i < LoginChallengeService.MAX_ATTEMPTS - 1; i++) {
            assertThatThrownBy(() -> service.verify(challenge.challengeToken(), wrong(first)));
        }
        now = now.plus(LoginChallengeService.RESEND_COOLDOWN);
        service.resend(challenge.challengeToken());
        String second = lastCode();
        assertThatThrownBy(() -> service.verify(challenge.challengeToken(), wrong(second)));
        assertThatThrownBy(() -> service.verify(challenge.challengeToken(), second))
                .isInstanceOf(InvalidVerificationCodeException.class);
    }

    @Test
    @DisplayName("süresi dolan kod kabul edilmez")
    void expiredCodeIsRejected() {
        TwoFactorChallenge challenge = service.start(admin);
        String code = lastCode();
        now = now.plus(LoginChallengeService.CODE_TTL).plusSeconds(1);

        assertThatThrownBy(() -> service.verify(challenge.challengeToken(), code)).hasMessageContaining("süresi doldu");
    }

    @Test
    @DisplayName("bekleme süresi dolmadan yeni kod gönderilmez; dolunca eski kod geçersiz olur")
    void resendCooldown() {
        TwoFactorChallenge challenge = service.start(admin);
        String first = lastCode();
        assertThatThrownBy(() -> service.resend(challenge.challengeToken())).isInstanceOf(TooManyRequestsException.class);

        now = now.plus(LoginChallengeService.RESEND_COOLDOWN);
        service.resend(challenge.challengeToken());
        String second = lastCode();
        if (!first.equals(second)) {
            assertThatThrownBy(() -> service.verify(challenge.challengeToken(), first));
        }
        assertThat(service.verify(challenge.challengeToken(), second)).isEqualTo(admin.getId());
    }

    @Test
    @DisplayName("uydurma anahtarla kod denenemez")
    void unknownTokenIsRejected() {
        service.start(admin);
        String code = lastCode();
        assertThatThrownBy(() -> service.verify("uydurma", code)).isInstanceOf(InvalidVerificationCodeException.class);
    }

    @Test
    @DisplayName("saatte sınırlı sayıda giriş kodu istenir; bir saat sonra yeniden istenebilir")
    void openChallengesPerHourAreLimited() {
        for (int i = 0; i < LoginChallengeService.MAX_OPEN_PER_HOUR; i++) service.start(admin);
        assertThatThrownBy(() -> service.start(admin)).isInstanceOf(TooManyRequestsException.class);

        now = now.plus(Duration.ofMinutes(61));
        assertThat(service.start(admin).challengeToken()).isNotBlank();
    }

    @Test
    @DisplayName("kod ve anahtar veritabanında açık halde durmaz; ekrana e-postanın tamamı gitmez")
    void secretsAreHashed() {
        TwoFactorChallenge challenge = service.start(admin);
        var stored = repository.findAll().get(0);

        assertThat(stored.getTokenHash()).isNotEqualTo(challenge.challengeToken());
        assertThat(stored.getCodeHash()).doesNotContain(lastCode());
        assertThat(challenge.email()).isEqualTo("yo•••@test.local");
    }

    @Test
    @DisplayName("TÜM CİHAZLARDAN ÇIK: sürüm artar ve kullanıcı nesnesinin sonradan kaydedilmesi onu geri almaz")
    void tokenVersionSurvivesStaleSave() {
        User stale = userRepository.findById(admin.getId()).orElseThrow();
        userRepository.bumpTokenVersion(admin.getId());
        userRepository.bumpTokenVersion(admin.getId());

        stale.setDisplayName("Yeni Ad");
        userRepository.save(stale);

        assertThat(userRepository.findTokenVersion(admin.getId())).isEqualTo(2);
        assertThat(userRepository.findById(admin.getId()).orElseThrow().getDisplayName()).isEqualTo("Yeni Ad");
    }
}
