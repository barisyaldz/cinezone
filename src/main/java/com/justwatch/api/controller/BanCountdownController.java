package com.justwatch.api.controller;

import com.justwatch.api.service.BanCountdownService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ban e-postasındaki geri sayım görseli. Önbelleğe alınmamalı: e-posta her açıldığında
 * o anki kalan süre çizilsin (Gmail'in görsel vekili de bu başlıklara uyar).
 */
@RestController
public class BanCountdownController {

    private final BanCountdownService countdownService;

    public BanCountdownController(BanCountdownService countdownService) {
        this.countdownService = countdownService;
    }

    @GetMapping("/api/public/ban-countdown/{sanctionId}.gif")
    public ResponseEntity<byte[]> countdown(@PathVariable Long sanctionId, @RequestParam("t") String token) {
        if (!countdownService.verify(sanctionId, token)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_GIF)
                .cacheControl(CacheControl.noStore().mustRevalidate())
                .header("Pragma", "no-cache")
                .header("Expires", "0")
                .body(countdownService.gifFor(sanctionId));
    }
}
