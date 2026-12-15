package com.justwatch.api.service;

import com.justwatch.api.exception.ForbiddenException;
import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.dto.AuthResponseDto;
import com.justwatch.api.dto.LoginRequestDto;
import com.justwatch.api.dto.RegisterRequestDto;
import com.justwatch.api.exception.InvalidVerificationCodeException;
import com.justwatch.api.exception.TooManyRequestsException;
import com.justwatch.api.model.EmailVerificationToken;
import com.justwatch.api.model.PasswordResetToken;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.EmailVerificationTokenRepository;
import com.justwatch.api.repository.PasswordResetTokenRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.security.JWTUtil;
import com.justwatch.api.security.TwoFactorPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static com.justwatch.api.service.VerificationThrottleService.PURPOSE_EMAIL_VERIFICATION;
import static com.justwatch.api.service.VerificationThrottleService.PURPOSE_PASSWORD_RESET;

@Service
public class UserService {

    private static final SecureRandom RANDOM = new SecureRandom();

    /** 6 haneli kodun ömrü. Kısa tutulması kaba kuvvet penceresini daraltır. */
    private static final Duration CODE_TTL = Duration.ofMinutes(3);

    /**
     * Kod doğrulandıktan sonra yeni şifreyi belirlemek için kalan süre.
     * Koddan ayrıdır: kullanıcıya şifre yazmak için makul zaman bırakır.
     */
    private static final Duration RESET_TOKEN_TTL = Duration.ofHours(1);

    /**
     * Yeni kod istemek için beklenecek süre. Kodun ömrü (CODE_TTL) ile aynı tutulur:
     * ekranda gösterilen sayaç sıfırlanana kadar eldeki kod geçerlidir, sayaç bitince
     * hem kod geçersizdir hem de "yeniden gönder" açılır. İki süre ayrışsa ekran ya
     * olu kod bekletir ya da kotayı boşa harcayan istek gönderir.
     */
    private static final Duration RESEND_COOLDOWN = CODE_TTL;

    /**
     * Şifre BAŞARIYLA sıfırlandıktan sonra yeni bir sıfırlama isteği için beklenecek süre.
     * Kod gönderme bekleme süresinden (RESEND_COOLDOWN) ayrıdır: bu sayaç yalnızca
     * tamamlanmış bir sıfırlamadan sonra işler, yani kodu hiç almamış kullanıcı
     * burada kilitlenmez.
     */
    private static final Duration RESET_COMPLETED_COOLDOWN = Duration.ofHours(24);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JWTUtil jwtUtil;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailService emailService;
    private final VerificationThrottleService throttleService;
    private final LoginNotificationService loginNotificationService;
    private final PasswordHistoryService passwordHistoryService;
    private final ModerationService moderationService;
    private final LoginThrottleService loginThrottleService;
    private final LoginChallengeService loginChallengeService;
    private final AuditService auditService;

    @Value("${app.two-factor.enabled:true}")
    private boolean twoFactorEnabled = true;

    @Value("${app.two-factor.exempt-domain:}")
    private String twoFactorExemptDomain = "";

    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JWTUtil jwtUtil,
                       EmailVerificationTokenRepository emailVerificationTokenRepository,
                       PasswordResetTokenRepository passwordResetTokenRepository,
                       EmailService emailService,
                       VerificationThrottleService throttleService,
                       LoginNotificationService loginNotificationService,
                       PasswordHistoryService passwordHistoryService,
                       ModerationService moderationService,
                       LoginThrottleService loginThrottleService,
                       LoginChallengeService loginChallengeService,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.emailVerificationTokenRepository = emailVerificationTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.emailService = emailService;
        this.throttleService = throttleService;
        this.loginNotificationService = loginNotificationService;
        this.passwordHistoryService = passwordHistoryService;
        this.moderationService = moderationService;
        this.loginThrottleService = loginThrottleService;
        this.loginChallengeService = loginChallengeService;
        this.auditService = auditService;
    }

    /** @param ip isteğin geldiği IP; yasaklı IP'den kayıt reddedilir. null olabilir. */
    @Transactional
    public void registerUser(RegisterRequestDto registerRequest, String ip) {
        moderationService.requireCanRegisterFrom(ip);

        if (userRepository.existsByEmail(registerRequest.getEmail())) {
            throw new RuntimeException("Bu e-posta adresi zaten kullanımda");
        }

        if (userRepository.existsByDisplayName(registerRequest.getDisplayName())) {
            throw new RuntimeException("Bu görünen ad zaten alınmış. Lütfen farklı bir ad seçin.");
        }

        // Kayıttaki ilk kod da 24 saatlik gönderim kotasından düşülür.
        throttleService.registerSend(registerRequest.getEmail(), PURPOSE_EMAIL_VERIFICATION);

        User user = new User();
        user.setEmail(registerRequest.getEmail());
        user.setPassword(passwordEncoder.encode(registerRequest.getPassword()));
        user.setDisplayName(registerRequest.getDisplayName());
        user.setRole("USER");
        user.setEnabled(false);

        userRepository.save(user);

        issueVerificationCode(user);
    }

    /**
     * Yönetici hesaplarında şifre yetmez: token yerine e-postaya giden kodun doğrulama anahtarı döner
     * (AuthResponseDto.twoFactor) ve giriş completeTwoFactorLogin ile tamamlanır.
     *
     * @param ip        isteğin geldiği IP; bildirim maili için. null olabilir.
     * @param userAgent tarayıcı/cihaz bilgisi; bildirim maili için. null olabilir.
     */
    public AuthResponseDto authenticateUser(LoginRequestDto loginRequest, String ip, String userAgent) {
        loginThrottleService.registerAttempt(loginRequest.getEmail(), ip);

        User user = userRepository.findByEmail(loginRequest.getEmail())
                .orElseThrow(() -> new RuntimeException("E-posta adresi veya şifre hatalı."));

        if (!passwordEncoder.matches(loginRequest.getPassword(), user.getPassword())) {
            throw new RuntimeException("E-posta adresi veya şifre hatalı.");
        }
        loginThrottleService.registerSuccess(loginRequest.getEmail(), ip);
        requireLoginAllowed(user, ip);

        if (TwoFactorPolicy.requiredFor(user, twoFactorEnabled, twoFactorExemptDomain)) {
            return AuthResponseDto.pendingTwoFactor(loginChallengeService.start(user));
        }
        return openSession(user, ip, userAgent, false);
    }

    /** Girişin ikinci adımı. Kod beklenirken hesap kapatılmış ya da yasaklanmış olabilir: yeniden bakılır. */
    public AuthResponseDto completeTwoFactorLogin(String challengeToken, String code, String ip, String userAgent) {
        Long userId = loginChallengeService.verify(challengeToken, code);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));
        requireLoginAllowed(user, ip);
        return openSession(user, ip, userAgent, true);
    }

    private void requireLoginAllowed(User user, String ip) {
        if (Boolean.FALSE.equals(user.getEnabled())) {
            boolean waitingForVerification = emailVerificationTokenRepository
                    .existsByUserAndUsed(user, false);
            if (waitingForVerification) {
                throw new RuntimeException("Email adresi doğrulanmadı. Lütfen e-postanızı kontrol edin.");
            }
            throw new RuntimeException("Hesabınız devre dışı bırakılmış. Destek için yöneticiyle iletişime geçin.");
        }
        moderationService.banMessage(user.getId()).ifPresent(msg -> {
            throw new ForbiddenException(msg);
        });
        if (moderationService.isBlockedByIp(user, ip)) {
            throw new ForbiddenException(ModerationService.IP_BLOCKED_MESSAGE);
        }
    }

    private AuthResponseDto openSession(User user, String ip, String userAgent, boolean twoFactorPassed) {
        String token = jwtUtil.createToken(user, twoFactorPassed);

        if (!"USER".equals(user.getRole())) {
            auditService.recordLogin(user, ip, LoginNotificationService.describeDevice(userAgent), twoFactorPassed);
        }

        // Async: kullanıcı konum sorgusunu ve SMTP yi beklemez.
        loginNotificationService.recordLogin(user, ip, userAgent);

        return new AuthResponseDto(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole(), token, user.getAvatarUrl());
    }

    @Transactional
    public void verifyEmail(String token) {
        EmailVerificationToken verificationToken = emailVerificationTokenRepository.findByToken(token)
                .orElseThrow(() -> new RuntimeException("Geçersiz doğrulama linki"));

        if (verificationToken.isUsed()) {
            throw new RuntimeException("Bu doğrulama linki daha önce kullanılmış");
        }

        if (verificationToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("Doğrulama linkinin süresi dolmuş. Lütfen yeni link isteyin.");
        }

        User user = verificationToken.getUser();
        user.setEnabled(true);
        userRepository.save(user);

        verificationToken.setUsed(true);
        emailVerificationTokenRepository.save(verificationToken);

        throttleService.clear(user.getEmail(), PURPOSE_EMAIL_VERIFICATION);
    }

    @Transactional
    public void verifyEmailByCode(String email, String code) {
        // Var olmayan e-posta için kota kaydı oluşturmayız; aksi halde saldırgan
        // rastgele adreslerle tabloyu şişirebilir.
        if (!userRepository.existsByEmail(email)) {
            throw new InvalidVerificationCodeException("Geçersiz doğrulama kodu. Lütfen tekrar kontrol edin.", null);
        }

        // Kota önce düşülür: hak bittiyse kod hiç kontrol edilmez, hesap kilitlenir.
        int remaining = throttleService.registerAttempt(email, PURPOSE_EMAIL_VERIFICATION);

        // NOT: "yeni kod isteyin" DEMIYORUZ. Kod hâlâ geçerliyse ekrandaki
        // "yeniden gönder" düğmesi kapalı olur; kullanıcıya yapamayacağı şeyi
        // önermek yerine kodu kontrol edip tekrar denemesini söylüyoruz.
        EmailVerificationToken verificationToken = emailVerificationTokenRepository
                .findTopByUser_EmailAndUsedFalseOrderByIdDesc(email)
                .orElseThrow(() -> new InvalidVerificationCodeException(
                        "Geçersiz doğrulama kodu. Lütfen kodu kontrol edip tekrar deneyin.", remaining));

        if (verificationToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new InvalidVerificationCodeException(
                    "Doğrulama kodunun süresi dolmuş. Lütfen yeni kod isteyin.", remaining);
        }

        if (!codesMatch(verificationToken.getVerificationCode(), code)) {
            throw new InvalidVerificationCodeException(
                    "Geçersiz doğrulama kodu. Lütfen kodu kontrol edip tekrar deneyin.", remaining);
        }

        User user = verificationToken.getUser();
        user.setEnabled(true);
        userRepository.save(user);

        verificationToken.setUsed(true);
        emailVerificationTokenRepository.save(verificationToken);

        throttleService.clear(email, PURPOSE_EMAIL_VERIFICATION);
    }

    @Transactional
    public void resendVerification(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));

        if (Boolean.TRUE.equals(user.getEnabled())) {
            throw new RuntimeException("Bu hesap zaten doğrulanmış");
        }
        // enabled=false hem "e-postası doğrulanmamış" hem "admin devre dışı bıraktı" demek.
        // Bekleyen doğrulama kodu yoksa hesap doğrulanmış ama kapatılmıştır: yeni kod
        // verilirse kullanıcı kodu girip hesabını kendisi yeniden açabilirdi.
        if (!emailVerificationTokenRepository.existsByUserAndUsed(user, false)) {
            throw new ForbiddenException("Hesabınız devre dışı bırakılmış. Destek için yöneticiyle iletişime geçin.");
        }

        // Kilit varsa kotayı harcamadan önce hata ver.
        throttleService.assertNotLocked(email, PURPOSE_EMAIL_VERIFICATION);

        long wait = remainingCooldownSeconds(
                emailVerificationTokenRepository.findTopByUser_EmailOrderByIdDesc(email)
                        .map(EmailVerificationToken::getCreatedAt)
                        .orElse(null));
        if (wait > 0) {
            throw codeAlreadySent(wait);
        }

        throttleService.registerSend(email, PURPOSE_EMAIL_VERIFICATION);

        emailVerificationTokenRepository.deleteAllByUser(user);
        issueVerificationCode(user);
    }

    @Transactional
    public void forgotPassword(String email) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty() || Boolean.FALSE.equals(userOpt.get().getEnabled())) {
            return;
        }

        User user = userOpt.get();

        // Kilit/bekleme artık SESSIZ DEĞİL. Eskiden nötr 200 dönüyordu ve
        // kullanıcı "yeniden kod gönder"e basıp hiçbir şey olmadığını görüyordu;
        // sebebi öğrenmek, e-postanın kayıtlı olduğunu gizlemekten önemli bulundu
        // (bkz. EKSIKLER.txt bölüm 10).
        throttleService.assertNotLocked(email, PURPOSE_PASSWORD_RESET);

        PasswordResetToken lastToken = passwordResetTokenRepository
                .findTopByUser_EmailOrderByIdDesc(email)
                .orElse(null);

        // Şifre son 24 saat içinde zaten sıfırlandıysa yeni isteği reddet.
        // Yönetici hesapları (ADMIN/SUPERADMIN) bu beklemeden muaftır: site
        // yönetimi kendi hesabına 24 saat kilitlenmemeli.
        long resetWait = isStaff(user) ? 0 : completedResetCooldownSeconds(lastToken);
        if (resetWait > 0) {
            throw new TooManyRequestsException(
                    "Bu hesabın şifresi son 24 saat içinde zaten sıfırlandı. Güvenlik nedeniyle "
                            + "yeni bir şifre sıfırlama isteği için "
                            + humanize(resetWait)
                            + " beklemeniz gerekiyor. Lütfen son belirlediğiniz şifreyle giriş yapmayı deneyin.",
                    TooManyRequestsException.PASSWORD_RESET_COOLDOWN,
                    resetWait);
        }

        // Eldeki kod hâlâ geçerliyse yeni kod ÜRETİLMEZ. Bekleme süresi sunucuda
        // tutulduğu için farklı sekme/cihaz da aynı süreye tabidir; kalan süreyi
        // yanıtta dönüyoruz ki ekranın sayacı gerçek süreyi göstersin.
        long wait = remainingCooldownSeconds(
                lastToken == null ? null : lastToken.getCreatedAt());
        if (wait > 0) {
            throw codeAlreadySent(wait);
        }

        // Kota dolduysa kilit uygulanır, bilgilendirme maili gider ve
        // VerificationLockedException 429 olarak kullanıcıya yansır.
        throttleService.registerSend(email, PURPOSE_PASSWORD_RESET);

        passwordResetTokenRepository.deleteAllByUser(user);

        LocalDateTime now = LocalDateTime.now();
        String token = UUID.randomUUID().toString();
        String code = newCode();
        passwordResetTokenRepository.save(
                new PasswordResetToken(token, user, now.plus(RESET_TOKEN_TTL), code, now.plus(CODE_TTL))
        );

        emailService.sendPasswordResetCode(user.getEmail(), user.getDisplayName(), code, codeTtlMinutes());
    }

    @Transactional
    public String verifyResetCode(String email, String code) {
        if (!userRepository.existsByEmail(email)) {
            throw new InvalidVerificationCodeException("Geçersiz doğrulama kodu. Lütfen tekrar kontrol edin.", null);
        }

        int remaining = throttleService.registerAttempt(email, PURPOSE_PASSWORD_RESET);

        PasswordResetToken resetToken = passwordResetTokenRepository
                .findTopByUser_EmailAndUsedFalseOrderByIdDesc(email)
                .orElseThrow(() -> new InvalidVerificationCodeException(
                        "Geçersiz doğrulama kodu. Lütfen kodu kontrol edip tekrar deneyin.", remaining));

        if (resetToken.getCodeExpiresAt().isBefore(LocalDateTime.now())) {
            throw new InvalidVerificationCodeException(
                    "Doğrulama kodunun süresi dolmuş. Lütfen yeni kod isteyin.", remaining);
        }

        if (!codesMatch(resetToken.getCode(), code)) {
            throw new InvalidVerificationCodeException(
                    "Geçersiz doğrulama kodu. Lütfen kodu kontrol edip tekrar deneyin.", remaining);
        }

        throttleService.clear(email, PURPOSE_PASSWORD_RESET);
        return resetToken.getToken();
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        PasswordResetToken resetToken = passwordResetTokenRepository.findByToken(token)
                .orElseThrow(() -> new RuntimeException("Geçersiz veya süresi dolmuş şifre sıfırlama linki"));

        if (resetToken.isUsed()) {
            throw new RuntimeException("Bu şifre sıfırlama linki daha önce kullanılmış");
        }

        if (resetToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("Şifre sıfırlama linkinin süresi dolmuş. Lütfen tekrar isteyin.");
        }

        User user = resetToken.getUser();
        // Eski şifrelerden biriyse token TÜKETİLMEDEN hata döner; kullanıcı aynı
        // ekranda farklı bir şifre deneyebilir.
        passwordHistoryService.changePassword(user, newPassword);
        userRepository.save(user);
        // Ekran yeni şifreyle otomatik giriş yapar; eski hatalı denemelerin kilidine takılmasın.
        loginThrottleService.clearAccount(user.getEmail());
        // Şifreyi bilen birinin başlattığı yarım girişler de düşer.
        loginChallengeService.clear(user.getId());

        resetToken.setUsed(true);
        resetToken.setUsedAt(LocalDateTime.now());
        passwordResetTokenRepository.save(resetToken);
    }

    // ---------------------------------------------------------------- internals

    private void issueVerificationCode(User user) {
        String token = UUID.randomUUID().toString();
        String code = newCode();
        emailVerificationTokenRepository.save(
                new EmailVerificationToken(token, user, LocalDateTime.now().plus(CODE_TTL), code)
        );

        emailService.sendVerificationEmail(user.getEmail(), user.getDisplayName(), code, codeTtlMinutes());
    }

    private static long codeTtlMinutes() {
        return CODE_TTL.toMinutes();
    }

    private static String newCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    /** Kod karşılaştırması; zamanlama saldırısına karşı sabit süreli. */
    private static boolean codesMatch(String expected, String provided) {
        if (expected == null || provided == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
    }

    /** Son gönderimden bu yana bekleme süresi dolmadıysa kalan saniye, dolduysa 0. */
    /**
     * "Kod zaten gönderildi" hatası. Kalan süreyi hem metinde hem makine okunur
     * alanda döner; ekran sayacını buna göre kurar.
     */
    private static TooManyRequestsException codeAlreadySent(long wait) {
        return new TooManyRequestsException(
                "Bu e-posta adresine zaten bir doğrulama kodu gönderildi ve kod hâlâ geçerli. "
                        + "Yeni kod isteyebilmek için " + humanize(wait) + " beklemeniz gerekiyor.",
                TooManyRequestsException.CODE_ALREADY_SENT,
                wait);
    }

    /** Yönetici hesabı mı? 24 saatlik sıfırlama beklemesi bunlara uygulanmaz. */
    private static boolean isStaff(User user) {
        String role = user.getRole();
        return "ADMIN".equalsIgnoreCase(role) || "SUPERADMIN".equalsIgnoreCase(role);
    }

    /**
     * Tamamlanmış bir sıfırlamadan sonra kalan bekleme süresi (saniye).
     * Kullanılmamış kayıtlar ve 24 saati geçmiş kayıtlar için 0 döner.
     * Eski kayıtlarda used_at boş olabilir; o durumda kodun üretim anına düşeriz.
     */
    private static long completedResetCooldownSeconds(PasswordResetToken lastToken) {
        if (lastToken == null || !lastToken.isUsed()) {
            return 0;
        }

        LocalDateTime completedAt = lastToken.getUsedAt() != null
                ? lastToken.getUsedAt()
                : lastToken.getCreatedAt();
        if (completedAt == null) {
            return 0;
        }

        LocalDateTime readyAt = completedAt.plus(RESET_COMPLETED_COOLDOWN);
        LocalDateTime now = LocalDateTime.now();
        if (!now.isBefore(readyAt)) {
            return 0;
        }
        return Math.max(1, Duration.between(now, readyAt).toSeconds());
    }

    /** "3 saat 20 dakika" / "2 dakika 14 saniye" gibi okunabilir süre metni. */
    private static String humanize(long seconds) {
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        if (hours > 0) {
            return hours + " saat " + minutes + " dakika";
        }
        if (minutes > 0) {
            return minutes + " dakika " + secs + " saniye";
        }
        return Math.max(secs, 1) + " saniye";
    }

    private static long remainingCooldownSeconds(LocalDateTime lastSentAt) {
        if (lastSentAt == null) {
            return 0;
        }
        LocalDateTime readyAt = lastSentAt.plus(RESEND_COOLDOWN);
        LocalDateTime now = LocalDateTime.now();
        if (!now.isBefore(readyAt)) {
            return 0;
        }
        return Math.max(1, Duration.between(now, readyAt).toSeconds());
    }
}
