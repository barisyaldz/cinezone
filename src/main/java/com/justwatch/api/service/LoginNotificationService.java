package com.justwatch.api.service;

import com.justwatch.api.config.AsyncConfig;
import com.justwatch.api.model.LoginHistory;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.LoginHistoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Başarılı girişi kaydeder ve kullanıcıyı e-posta ile bilgilendirir.
 *
 * Tamamı @Async: konum sorgusu (ağ) ve SMTP gönderimi birlikte birkaç saniye
 * tutabiliyor. Login isteğinin bunu beklemesi için bir sebep yok.
 * Bildirim başarısız olsa bile giriş başarılı sayılır.
 */
@Service
public class LoginNotificationService {

    private static final Logger log = LoggerFactory.getLogger(LoginNotificationService.class);

    private final LoginHistoryRepository loginHistoryRepository;
    private final GeoIpService geoIpService;
    private final EmailService emailService;

    /** false yapılırsa sadece kayıt tutulur, mail gönderilmez. */
    @Value("${app.login-alert.enabled:true}")
    private boolean alertEnabled;

    /** true ise yalnızca daha önce görülmemiş IP lerde mail gider (Google davranışı). */
    @Value("${app.login-alert.only-new-device:false}")
    private boolean onlyNewDevice;

    public LoginNotificationService(LoginHistoryRepository loginHistoryRepository,
                                    GeoIpService geoIpService,
                                    EmailService emailService) {
        this.loginHistoryRepository = loginHistoryRepository;
        this.geoIpService = geoIpService;
        this.emailService = emailService;
    }

    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    @Transactional
    public void recordLogin(User user, String ip, String userAgent) {
        try {
            boolean knownIp = ip != null && loginHistoryRepository.existsByUserIdAndIpAddress(user.getId(), ip);
            String location = geoIpService.describe(ip);
            LocalDateTime when = LocalDateTime.now();

            loginHistoryRepository.save(new LoginHistory(user.getId(), ip, location, trim(userAgent)));

            if (!alertEnabled || (onlyNewDevice && knownIp)) {
                return;
            }

            emailService.sendLoginAlertEmail(
                    user.getEmail(),
                    user.getDisplayName(),
                    when,
                    ip == null ? "Bilinmiyor" : ip,
                    location,
                    describeDevice(userAgent),
                    !knownIp);

        } catch (RuntimeException e) {
            // Bildirim, girişi bozmamalı.
            log.warn("Giriş bildirimi işlenemedi. userId={}", user.getId(), e);
        }
    }

    private static String trim(String userAgent) {
        if (userAgent == null) {
            return null;
        }
        return userAgent.length() > 512 ? userAgent.substring(0, 512) : userAgent;
    }

    /** Ham user-agent yerine okunabilir bir özet. */
    public static String describeDevice(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "Bilinmeyen cihaz";
        }

        String ua = userAgent.toLowerCase();

        String os = "Bilinmeyen sistem";
        if (ua.contains("windows")) os = "Windows";
        else if (ua.contains("android")) os = "Android";
        else if (ua.contains("iphone") || ua.contains("ipad")) os = "iOS";
        else if (ua.contains("mac os")) os = "macOS";
        else if (ua.contains("linux")) os = "Linux";

        String browser = "Bilinmeyen tarayıcı";
        if (ua.contains("edg/")) browser = "Edge";
        else if (ua.contains("opr/") || ua.contains("opera")) browser = "Opera";
        else if (ua.contains("chrome")) browser = "Chrome";
        else if (ua.contains("firefox")) browser = "Firefox";
        else if (ua.contains("safari")) browser = "Safari";

        return browser + " / " + os;
    }
}
