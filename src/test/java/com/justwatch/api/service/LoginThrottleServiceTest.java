package com.justwatch.api.service;

import com.justwatch.api.exception.TooManyRequestsException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static com.justwatch.api.service.LoginThrottleService.MAX_PER_ACCOUNT;
import static com.justwatch.api.service.LoginThrottleService.MAX_PER_IP;
import static com.justwatch.api.service.LoginThrottleService.WINDOW;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.assertThat;

class LoginThrottleServiceTest {

    private static final String EMAIL = "ada@test.local";
    private static final String IP = "1.2.3.4";

    private Instant now = Instant.parse("2026-03-01T12:00:00Z");
    private final LoginThrottleService service = new LoginThrottleService(new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    });

    private void attempts(int count, String email, String ip) {
        for (int i = 0; i < count; i++) service.registerAttempt(email, ip);
    }

    @Test
    @DisplayName("sınıra kadar izin verilir, sonraki deneme kalan süreyle reddedilir")
    void blocksAfterLimit() {
        attempts(MAX_PER_ACCOUNT, EMAIL, IP);
        now = now.plus(Duration.ofMinutes(5));

        var ex = catchThrowableOfType(TooManyRequestsException.class, () -> service.registerAttempt(EMAIL, IP));

        assertThat(ex.getCode()).isEqualTo(LoginThrottleService.CODE_LOGIN_LOCKED);
        assertThat(ex.getRetryAfterSeconds()).isEqualTo(600);
        assertThat(ex).hasMessageContaining("10 dakika");
    }

    @Test
    @DisplayName("pencere dolunca açılır; kilitliyken denemek süreyi uzatmaz")
    void reopensAfterWindow() {
        attempts(MAX_PER_ACCOUNT, EMAIL, IP);
        now = now.plus(WINDOW).minusSeconds(1);
        assertThatThrownBy(() -> service.registerAttempt(EMAIL, IP)).isInstanceOf(TooManyRequestsException.class);

        now = now.plusSeconds(1);
        assertThatCode(() -> service.registerAttempt(EMAIL, IP)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("e-postanın büyük/küçük harfini değiştirmek sayacı sıfırlamaz")
    void emailCaseDoesNotMatter() {
        attempts(MAX_PER_ACCOUNT, EMAIL, IP);
        assertThatThrownBy(() -> service.registerAttempt(" ADA@test.local ", IP))
                .isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    @DisplayName("başka IP'deki gerçek sahibi kilitlenmez")
    void ownerOnAnotherIpIsNotLockedOut() {
        attempts(MAX_PER_ACCOUNT, EMAIL, IP);
        assertThatCode(() -> service.registerAttempt(EMAIL, "5.6.7.8")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("başarılı giriş hesabın sayacını sıfırlar")
    void successClearsAccount() {
        attempts(MAX_PER_ACCOUNT, EMAIL, IP);
        service.registerSuccess(EMAIL, IP);
        assertThatCode(() -> attempts(MAX_PER_ACCOUNT, EMAIL, IP)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("şifre yenilenince hesabın kilidi kalkar, başka hesabınki kalmaya devam eder")
    void passwordResetClearsOnlyThatAccount() {
        attempts(MAX_PER_ACCOUNT, EMAIL, IP);
        attempts(MAX_PER_ACCOUNT, "baska@test.local", IP);

        service.clearAccount(EMAIL);

        assertThatCode(() -> service.registerAttempt(EMAIL, IP)).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.registerAttempt("baska@test.local", IP))
                .isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    @DisplayName("tek IP'den çok hesap denemek sınırlanır; araya kendi hesabıyla giriş sokmak sıfırlamaz")
    void ipLimitCannotBeResetByOwnLogin() {
        for (int i = 0; i < MAX_PER_IP; i++) {
            service.registerAttempt("kurban" + i + "@test.local", IP);
            if (i % 10 == 0 && i > 0) {
                service.registerAttempt("saldirgan@test.local", IP);
                service.registerSuccess("saldirgan@test.local", IP);
            }
        }
        assertThatThrownBy(() -> service.registerAttempt("yeni@test.local", IP))
                .isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    @DisplayName("temizlik yalnız süresi dolan sayaçları siler")
    void purgeKeepsActiveCounters() {
        attempts(MAX_PER_ACCOUNT, EMAIL, IP);
        service.purgeExpired();
        assertThatThrownBy(() -> service.registerAttempt(EMAIL, IP)).isInstanceOf(TooManyRequestsException.class);
    }
}
