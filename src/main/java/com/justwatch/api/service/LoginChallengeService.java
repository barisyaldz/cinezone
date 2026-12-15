package com.justwatch.api.service;

import com.justwatch.api.dto.AuthResponseDto.TwoFactorChallenge;
import com.justwatch.api.exception.InvalidVerificationCodeException;
import com.justwatch.api.exception.TooManyRequestsException;
import com.justwatch.api.model.LoginChallenge;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.LoginChallengeRepository;
import com.justwatch.api.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Yönetici girişinin ikinci adımı: şifre doğruysa e-postaya 6 haneli kod gider.
 *
 * Kod tek başına işe yaramaz; yalnız şifreyi doğru giren tarayıcıya verilen 256 bitlik anahtarla
 * birlikte geçerlidir. Bu yüzden dışarıdan biri yöneticinin e-postasını yazarak onu kilitleyemez.
 *
 * Kaba kuvvet: bir girişte MAX_ATTEMPTS deneme, bir saatte en fazla MAX_OPEN_PER_HOUR tamamlanmamış
 * giriş. Şifreyi bilen biri bile saatte en çok 50 kod deneyebilir (1.000.000 olasılık).
 *
 * Metotlar bilerek @Transactional değil: hata fırlatılınca harcanan deneme hakkı geri alınmasın.
 */
@Service
public class LoginChallengeService {

    static final int MAX_ATTEMPTS = 5;
    static final int MAX_SENDS = 3;
    static final int MAX_OPEN_PER_HOUR = 10;
    static final Duration CODE_TTL = Duration.ofMinutes(5);
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);

    public static final String CODE_TOO_MANY_LOGIN_CODES = "TOO_MANY_LOGIN_CODES";
    private static final String EXPIRED = "Giriş süresi doldu. Lütfen yeniden giriş yapın.";
    private static final String NO_ATTEMPTS = "Çok fazla hatalı kod girildi. Lütfen yeniden giriş yapın.";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final LoginChallengeRepository repository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private final Clock clock;

    @Autowired
    public LoginChallengeService(LoginChallengeRepository repository, UserRepository userRepository,
                                 EmailService emailService) {
        this(repository, userRepository, emailService, Clock.systemDefaultZone());
    }

    LoginChallengeService(LoginChallengeRepository repository, UserRepository userRepository,
                          EmailService emailService, Clock clock) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.clock = clock;
    }

    /** Kodu üretip gönderir. Şifre doğrulandıktan SONRA çağrılmalıdır. */
    public TwoFactorChallenge start(User user) {
        LocalDateTime now = now();
        if (repository.countByUserIdAndUsedFalseAndCreatedAtAfter(user.getId(), now.minusHours(1)) >= MAX_OPEN_PER_HOUR) {
            throw new TooManyRequestsException("Son bir saatte çok fazla giriş kodu istendi. Lütfen daha sonra tekrar deneyin.",
                    CODE_TOO_MANY_LOGIN_CODES, Duration.ofHours(1).toSeconds());
        }
        String token = newToken();
        String code = newCode();
        repository.save(new LoginChallenge(user.getId(), hash(token), codeHash(token, code), now, now.plus(CODE_TTL)));
        emailService.sendLoginCode(user.getEmail(), user.getDisplayName(), code, CODE_TTL.toMinutes());
        return describe(token, user);
    }

    public TwoFactorChallenge resend(String token) {
        LoginChallenge challenge = require(token);
        User user = userRepository.findById(challenge.getUserId())
                .orElseThrow(() -> new InvalidVerificationCodeException(EXPIRED, 0));
        if (challenge.getAttempts() >= MAX_ATTEMPTS || challenge.getSendCount() >= MAX_SENDS) {
            throw new TooManyRequestsException("Bu giriş için kod hakkınız bitti. Lütfen yeniden giriş yapın.");
        }
        LocalDateTime now = now();
        String code = newCode();
        if (repository.replaceCode(challenge.getId(), codeHash(token, code), now, now.plus(CODE_TTL), MAX_SENDS,
                now.minus(RESEND_COOLDOWN)) == 0) {
            long wait = Math.max(1, Duration.between(now, challenge.getLastSentAt().plus(RESEND_COOLDOWN)).toSeconds());
            throw new TooManyRequestsException("Yeni kod isteyebilmek için " + wait + " saniye beklemeniz gerekiyor.",
                    TooManyRequestsException.CODE_ALREADY_SENT, wait);
        }
        emailService.sendLoginCode(user.getEmail(), user.getDisplayName(), code, CODE_TTL.toMinutes());
        return describe(token, user);
    }

    /** Kod doğruysa girişi yapan kullanıcının id'si; kod bir daha kullanılamaz. */
    public Long verify(String token, String code) {
        LoginChallenge challenge = require(token);
        // Hak, kod karşılaştırılmadan ÖNCE harcanır.
        if (repository.takeAttempt(challenge.getId(), MAX_ATTEMPTS, now()) == 0) {
            throw new InvalidVerificationCodeException(challenge.getAttempts() >= MAX_ATTEMPTS ? NO_ATTEMPTS
                    : "Kodun süresi doldu. Yeni kod isteyin ya da yeniden giriş yapın.", 0);
        }
        if (!MessageDigest.isEqual(bytes(challenge.getCodeHash()), bytes(codeHash(token, code)))) {
            int remaining = Math.max(0, MAX_ATTEMPTS - challenge.getAttempts() - 1);
            throw new InvalidVerificationCodeException(
                    remaining == 0 ? NO_ATTEMPTS : "Kod hatalı. Kalan deneme hakkınız: " + remaining, remaining);
        }
        if (repository.markUsed(challenge.getId()) == 0) {
            throw new InvalidVerificationCodeException(EXPIRED, 0);
        }
        return challenge.getUserId();
    }

    public void clear(Long userId) {
        repository.deleteByUserId(userId);
    }

    @Scheduled(initialDelay = 10 * 60 * 1000L, fixedDelay = 6 * 60 * 60 * 1000L)
    void purgeOld() {
        repository.deleteOlderThan(now().minusDays(1));
    }

    private LoginChallenge require(String token) {
        return repository.findByTokenHash(hash(token))
                .filter(c -> !c.isUsed())
                .orElseThrow(() -> new InvalidVerificationCodeException(EXPIRED, 0));
    }

    private static TwoFactorChallenge describe(String token, User user) {
        return new TwoFactorChallenge(token, maskEmail(user.getEmail()), CODE_TTL.toSeconds(), RESEND_COOLDOWN.toSeconds());
    }

    /** "ornekkisi@gmail.com" -> "or•••@gmail.com" */
    static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 0) return "•••";
        return email.substring(0, Math.min(2, at)) + "•••" + email.substring(at);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private static String newToken() {
        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }

    private static String newCode() {
        return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    /** Yalnız kodun özeti olsaydı 1.000.000 olasılık denenerek bulunurdu; veritabanında olmayan anahtarla karıştırılır. */
    private static String codeHash(String token, String code) {
        return hash(token + ":" + code);
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes(value)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
