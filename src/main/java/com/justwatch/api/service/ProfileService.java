package com.justwatch.api.service;

import com.justwatch.api.model.User;
import com.justwatch.api.repository.*;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.security.JWTUtil;
import com.justwatch.api.util.ImageType;
import jakarta.transaction.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

@Service
public class ProfileService {

    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordHistoryService passwordHistoryService;
    private final JWTUtil jwtUtil;
    private final AccountDeletionService accountDeletionService;

    public ProfileService(CurrentUserService currentUserService,
                          UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          PasswordHistoryService passwordHistoryService,
                          JWTUtil jwtUtil,
                          AccountDeletionService accountDeletionService) {
        this.currentUserService = currentUserService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordHistoryService = passwordHistoryService;
        this.jwtUtil = jwtUtil;
        this.accountDeletionService = accountDeletionService;
    }

    public User updateDisplayName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("Görünen ad zorunludur.");
        }
        String trimmed = displayName.trim();
        if (trimmed.length() < 2 || trimmed.length() > 50) {
            throw new IllegalArgumentException("Görünen ad 2-50 karakter arasında olmalıdır.");
        }
        User user = currentUserService.getCurrentUser();
        user.setDisplayName(trimmed);
        return userRepository.save(user);
    }

    /**
     * Şifre değişince daha önce verilmiş tüm token'lar geçersiz olur (JWTAuthenticationFilter).
     * İşlemi yapan oturum kapanmasın diye yeni token döner.
     */
    @Transactional
    public String changePassword(String oldPassword, String newPassword) {
        if (oldPassword == null || oldPassword.isBlank()) throw new RuntimeException("Mevcut şifrenizi girin.");
        if (newPassword == null || newPassword.length() < 6) throw new RuntimeException("Yeni şifre en az 6 karakter olmalıdır.");

        User user = currentUserService.getCurrentUser();
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new RuntimeException("Mevcut şifreniz hatalı.");
        }
        passwordHistoryService.changePassword(user, newPassword);
        userRepository.save(user);
        return jwtUtil.createToken(user, currentUserService.isCurrentSessionTwoFactorPassed());
    }

    public User updateAvatar(String avatarUrl) {
        User user = currentUserService.getCurrentUser();
        user.setAvatarUrl(avatarUrl != null ? avatarUrl.trim() : null);
        return userRepository.save(user);
    }

    private static final long MAX_AVATAR_SIZE = 5 * 1024 * 1024;
    static final String AVATAR_DIR = "C:/api/uploads/avatars/";

    public User uploadAvatarFile(MultipartFile file, String baseUrl) {
        if (file == null || file.isEmpty()) throw new RuntimeException("Dosya boş olamaz");

        if (file.getSize() > MAX_AVATAR_SIZE) throw new RuntimeException("Dosya 5MB sınırını aşıyor");

        Long userId = currentUserService.getCurrentUserId();
        // Uzantı dosya adından alınmaz: "resim.html" adıyla yüklenen sayfa /api/avatars altında
        // çalışıp başkasının oturumunu çalabilirdi.
        String filename = userId + "_" + System.currentTimeMillis() + "." + detectType(file).extension();

        try {
            Path dir = Paths.get(AVATAR_DIR);
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("Dosya kaydedilemedi");
        }

        String avatarUrl = baseUrl + "/api/avatars/" + filename;
        User user = currentUserService.getCurrentUser();
        user.setAvatarUrl(avatarUrl);
        return userRepository.save(user);
    }

    private static ImageType detectType(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            return ImageType.detect(in.readNBytes(ImageType.HEADER_BYTES))
                    .orElseThrow(() -> new IllegalArgumentException("Sadece JPEG, PNG, GIF veya WebP yüklenebilir"));
        } catch (IOException e) {
            throw new RuntimeException("Dosya okunamadı");
        }
    }

    /** Geri alınamaz: açık kalmış bir oturumdan silinmesin diye şifre yeniden istenir. */
    @Transactional
    public void deleteAccount(String password) {
        User user = currentUserService.getCurrentUser();
        if ("SUPERADMIN".equals(user.getRole())) {
            throw new IllegalArgumentException("Site yöneticisi hesabı silinemez.");
        }
        if (password == null || !passwordEncoder.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("Şifreniz hatalı.");
        }
        accountDeletionService.delete(user);
    }
}
