package com.justwatch.api.service;

import com.justwatch.api.exception.VerificationLockedException;
import com.justwatch.api.model.User;
import com.justwatch.api.model.VerificationThrottle;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.VerificationThrottleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Doğrulama kodu kotasını yöneten servis.
 *
 * Kurallar (e-posta + amaç başına, 24 saatlik kayan pencere):
 *   - En fazla MAX_SENDS kod gönderimi. Kota dolduktan sonraki istek kodu göndermez, hesabı kilitler.
 *   - En fazla MAX_ATTEMPTS kod denemesi. Kota dolduktan sonraki deneme işlenmez, hesabı kilitler.
 * Deneme sayacı koda değil kullanıcıya bağlı olduğu için yeni kod isteyerek sıfırlanamaz.
 *
 * Tüm metotlar REQUIRES_NEW ile çalışır: çağıran işlem hata fırlatıp geri alınsa bile
 * sayaçlar ve kilit kalıcı olur. Kaba kuvvet korumasının doğru çalışması buna bağlıdır.
 */
@Service
public class VerificationThrottleService {

    public static final String PURPOSE_EMAIL_VERIFICATION = "EMAIL_VERIFICATION";
    public static final String PURPOSE_PASSWORD_RESET = "PASSWORD_RESET";

    public static final int MAX_SENDS = 3;
    public static final int MAX_ATTEMPTS = 10;

    private static final Duration WINDOW = Duration.ofHours(24);
    private static final Duration LOCK = Duration.ofHours(24);

    private static final String REASON_SEND_LIMIT = "SEND_LIMIT";
    private static final String REASON_ATTEMPT_LIMIT = "ATTEMPT_LIMIT";

    private static final Logger log = LoggerFactory.getLogger(VerificationThrottleService.class);

    private final VerificationThrottleRepository throttleRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;

    public VerificationThrottleService(VerificationThrottleRepository throttleRepository,
                                       UserRepository userRepository,
                                       EmailService emailService) {
        this.throttleRepository = throttleRepository;
        this.userRepository = userRepository;
        this.emailService = emailService;
    }

    /**
     * Kod gönderimini kaydeder. Kota dolmuşsa kod gönderilmeden kilit uygulanır.
     * Kalan gönderim hakkını döndürür.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int registerSend(String email, String purpose) {
        VerificationThrottle throttle = loadRolled(email, purpose);
        assertNotLocked(throttle, purpose);

        if (throttle.getSendCount() >= MAX_SENDS) {
            throw lockAndNotify(throttle, purpose, REASON_SEND_LIMIT);
        }

        throttle.setSendCount(throttle.getSendCount() + 1);
        throttleRepository.save(throttle);
        return MAX_SENDS - throttle.getSendCount();
    }

    /**
     * Bir kod denemesini kaydeder. Kod kontrol edilmeden ÖNCE çağrılmalıdır;
     * böylece kota dolduysa deneme hiç işlenmez. Kalan deneme hakkını döndürür.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int registerAttempt(String email, String purpose) {
        VerificationThrottle throttle = loadRolled(email, purpose);
        assertNotLocked(throttle, purpose);

        if (throttle.getAttemptCount() >= MAX_ATTEMPTS) {
            throw lockAndNotify(throttle, purpose, REASON_ATTEMPT_LIMIT);
        }

        throttle.setAttemptCount(throttle.getAttemptCount() + 1);
        throttleRepository.save(throttle);
        return MAX_ATTEMPTS - throttle.getAttemptCount();
    }

    /** Doğrulama başarıyla tamamlandı - kota kaydı silinir. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void clear(String email, String purpose) {
        throttleRepository.findByEmailAndPurpose(email, purpose)
                .ifPresent(throttleRepository::delete);
    }

    /** Kilit varsa hemen hata fırlatır; kota sayaçlarına dokunmaz. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void assertNotLocked(String email, String purpose) {
        throttleRepository.findByEmailAndPurpose(email, purpose)
                .ifPresent(t -> assertNotLocked(rollIfExpired(t), purpose));
    }

    // ---------------------------------------------------------------- internals

    private VerificationThrottle loadRolled(String email, String purpose) {
        VerificationThrottle throttle = throttleRepository.findByEmailAndPurpose(email, purpose)
                .orElseGet(() -> new VerificationThrottle(email, purpose));
        return rollIfExpired(throttle);
    }

    /** Kilit veya 24 saatlik pencere dolduysa sayaçları sıfırlar. */
    private VerificationThrottle rollIfExpired(VerificationThrottle throttle) {
        LocalDateTime now = LocalDateTime.now();

        if (throttle.getLockedUntil() != null && !now.isBefore(throttle.getLockedUntil())) {
            throttle.setLockedUntil(null);
            throttle.setLockReason(null);
            resetWindow(throttle, now);
            return throttle;
        }

        if (throttle.getLockedUntil() == null
                && throttle.getWindowStartedAt() != null
                && !now.isBefore(throttle.getWindowStartedAt().plus(WINDOW))) {
            resetWindow(throttle, now);
        }

        return throttle;
    }

    private void resetWindow(VerificationThrottle throttle, LocalDateTime now) {
        throttle.setWindowStartedAt(now);
        throttle.setSendCount(0);
        throttle.setAttemptCount(0);
    }

    private void assertNotLocked(VerificationThrottle throttle, String purpose) {
        LocalDateTime lockedUntil = throttle.getLockedUntil();
        if (lockedUntil == null) {
            return;
        }

        throw new VerificationLockedException(
                lockMessage(purpose, throttle.getLockReason(), lockedUntil),
                lockedUntil,
                secondsUntil(lockedUntil));
    }

    /** Kilidi uygular, kullanıcıya bilgilendirme maili yollar ve fırlatılacak hatayı döner. */
    private VerificationLockedException lockAndNotify(VerificationThrottle throttle, String purpose, String reason) {
        LocalDateTime lockedUntil = LocalDateTime.now().plus(LOCK);
        throttle.setLockedUntil(lockedUntil);
        throttle.setLockReason(reason);
        throttleRepository.save(throttle);

        notifyLock(throttle.getEmail(), purpose, reason, lockedUntil);

        return new VerificationLockedException(
                lockMessage(purpose, reason, lockedUntil),
                lockedUntil,
                secondsUntil(lockedUntil));
    }

    /** Bilgilendirme maili kilidi bozmamalı: SMTP hatası yutulur, kilit yine de geçerlidir. */
    private void notifyLock(String email, String purpose, String reason, LocalDateTime lockedUntil) {
        try {
            String displayName = userRepository.findByEmail(email)
                    .map(User::getDisplayName)
                    .orElse(email);

            emailService.sendVerificationLockedEmail(
                    email,
                    displayName,
                    PURPOSE_PASSWORD_RESET.equals(purpose),
                    REASON_SEND_LIMIT.equals(reason),
                    lockedUntil);
        } catch (RuntimeException e) {
            log.warn("Kilit bilgilendirme maili gönderilemedi: {}", email, e);
        }
    }

    private String lockMessage(String purpose, String reason, LocalDateTime lockedUntil) {
        String islem = PURPOSE_PASSWORD_RESET.equals(purpose) ? "Şifre sıfırlama" : "E-posta doğrulama";
        String sebep = REASON_SEND_LIMIT.equals(reason)
                ? "24 saat içinde en fazla " + MAX_SENDS + " kez kod isteyebilirsiniz"
                : "24 saat içinde en fazla " + MAX_ATTEMPTS + " kez kod deneyebilirsiniz";

        return islem + " işlemi güvenlik nedeniyle 24 saatliğine kilitlendi ("
                + sebep + "). Yeniden denemek için kalan süre: "
                + humanize(secondsUntil(lockedUntil))
                + ". Detaylar e-posta adresinize gönderildi.";
    }

    private static long secondsUntil(LocalDateTime target) {
        long seconds = Duration.between(LocalDateTime.now(), target).getSeconds();
        return Math.max(seconds, 0);
    }

    private static String humanize(long seconds) {
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        if (hours > 0) {
            return hours + " saat " + minutes + " dakika";
        }
        return Math.max(minutes, 1) + " dakika";
    }
}
