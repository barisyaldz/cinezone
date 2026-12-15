package com.justwatch.api.service;

import com.justwatch.api.model.PasswordHistory;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.PasswordHistoryRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Şifre tekrarını engeller ve şifre değişikliklerinin tarihini tutar.
 *
 * Geçmiş, bu özellik eklenmeden önce kayıt olmuş kullanıcılar için boştur;
 * bu yüzden kontrol her zaman kullanıcının MEVCUT hash'ini de kapsar.
 */
@Service
public class PasswordHistoryService {

    static final String REUSED_MESSAGE =
            "Bu şifreyi daha önce kullandınız. Lütfen daha önce kullanmadığınız bir şifre seçin.";

    private final PasswordHistoryRepository repository;
    private final PasswordEncoder passwordEncoder;

    public PasswordHistoryService(PasswordHistoryRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    /** Yeni şifre mevcut ya da eski şifrelerden biriyse hata fırlatır. */
    public void assertNotReused(User user, String rawPassword) {
        if (user.getPassword() != null && passwordEncoder.matches(rawPassword, user.getPassword())) {
            throw new IllegalArgumentException(REUSED_MESSAGE);
        }
        for (PasswordHistory h : repository.findByUserIdOrderByCreatedAtDesc(user.getId())) {
            if (passwordEncoder.matches(rawPassword, h.getPasswordHash())) {
                throw new IllegalArgumentException(REUSED_MESSAGE);
            }
        }
    }

    /**
     * Şifreyi değiştirir: eski hash geçmişe yazılır, yeni hash kullanıcıya konur ve
     * değişiklik tarihi damgalanır. Çağıran taraf kullanıcıyı kaydetmekten sorumludur.
     */
    public void changePassword(User user, String rawPassword) {
        assertNotReused(user, rawPassword);
        if (user.getPassword() != null) {
            repository.save(new PasswordHistory(user.getId(), user.getPassword()));
        }
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setPasswordChangedAt(LocalDateTime.now());
    }

}
