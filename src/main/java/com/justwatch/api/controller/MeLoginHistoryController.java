package com.justwatch.api.controller;

import com.justwatch.api.repository.LoginHistoryRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.LoginNotificationService;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/** Kullanıcının kendi hesabına yapılan son girişler; tanımadığı bir giriş varsa görebilsin. */
@RestController
@RequestMapping("/api/me/login-history")
public class MeLoginHistoryController {

    private static final int LIMIT = 10;

    private final LoginHistoryRepository loginHistoryRepository;
    private final CurrentUserService currentUserService;

    public MeLoginHistoryController(LoginHistoryRepository loginHistoryRepository, CurrentUserService currentUserService) {
        this.loginHistoryRepository = loginHistoryRepository;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<LoginDto> recent() {
        return loginHistoryRepository
                .findByUserIdOrderByCreatedAtDesc(currentUserService.getCurrentUserId(), PageRequest.of(0, LIMIT))
                .stream()
                .map(h -> new LoginDto(h.getId(), h.getCreatedAt(), h.getIpAddress(), h.getLocation(),
                        LoginNotificationService.describeDevice(h.getUserAgent())))
                .toList();
    }

    public record LoginDto(Long id, LocalDateTime createdAt, String ipAddress, String location, String device) {}
}
