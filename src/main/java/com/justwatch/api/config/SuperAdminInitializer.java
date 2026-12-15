package com.justwatch.api.config;

import com.justwatch.api.model.User;
import com.justwatch.api.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
public class SuperAdminInitializer {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.superadmin.email}")
    private String email;

    // Koda gömülü varsayılan şifre yok: SUPERADMIN_PASSWORD ortam değişkeninden gelir.
    @Value("${app.superadmin.password:}")
    private String password;

    public SuperAdminInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    @EventListener(ApplicationReadyEvent.class)
    public void init() {
        // Zaten bir SUPERADMIN varsa hiçbir şey yapma
        if (userRepository.existsByRole("SUPERADMIN")) {
            return;
        }

        Optional<User> existing = userRepository.findByEmail(email);
        if (existing.isPresent()) {
            // Mevcut kullanıcıyı SUPERADMIN yap
            User user = existing.get();
            user.setRole("SUPERADMIN");
            user.setEnabled(true);
            userRepository.save(user);
            log.info("=================================================");
            log.info("  Mevcut kullanıcı SUPERADMIN yapıldı: {}", email);
            log.info("=================================================");
        } else if (password == null || password.isBlank()) {
            log.warn("SUPERADMIN yok ve SUPERADMIN_PASSWORD tanımlı değil; hesap oluşturulmadı.");
        } else {
            // Yeni SUPERADMIN oluştur
            User user = new User();
            user.setEmail(email);
            user.setPassword(passwordEncoder.encode(password));
            user.setDisplayName("Site Yöneticisi");
            user.setRole("SUPERADMIN");
            user.setEnabled(true);
            userRepository.save(user);
            log.info("=================================================");
            log.info("  SUPERADMIN hesabı oluşturuldu!");
            log.info("  E-posta : {}", email);
            log.info("  Şifre SUPERADMIN_PASSWORD değişkeninden alındı.");
            log.info("=================================================");
        }
    }
}
