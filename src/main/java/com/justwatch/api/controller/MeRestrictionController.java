package com.justwatch.api.controller;

import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.ModerationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Oturumdaki kullanıcının aktif kısıtlamaları; arayüz yorum/mesaj alanını buna göre kilitler. */
@RestController
@RequestMapping("/api/me/restrictions")
public class MeRestrictionController {

    private final ModerationService moderationService;
    private final CurrentUserService currentUserService;

    public MeRestrictionController(ModerationService moderationService, CurrentUserService currentUserService) {
        this.moderationService = moderationService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public ResponseEntity<List<ModerationService.SanctionDto>> mine() {
        return ResponseEntity.ok(moderationService.activeFor(currentUserService.getCurrentUserId()));
    }
}
