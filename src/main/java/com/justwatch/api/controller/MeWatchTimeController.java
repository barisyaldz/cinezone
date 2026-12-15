package com.justwatch.api.controller;

import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.WatchGateService;
import com.justwatch.api.service.WatchTimeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

/** Oynatıcının gerçek izleme süresi kalp atışları. */
@RestController
@RequestMapping("/api/me/watch-time")
public class MeWatchTimeController {

    private final WatchTimeService watchTimeService;
    private final WatchGateService watchGateService;
    private final CurrentUserService currentUserService;

    public MeWatchTimeController(WatchTimeService watchTimeService, WatchGateService watchGateService,
                                 CurrentUserService currentUserService) {
        this.watchTimeService = watchTimeService;
        this.watchGateService = watchGateService;
        this.currentUserService = currentUserService;
    }

    /** Film sayfası: yorum/beğeni/puan ve "Mutlaka İzlemelisin" düğmeleri açık mı, ne kadar kaldı. */
    @GetMapping("/{videoId}/gate")
    public WatchGateService.Status gate(@PathVariable Long videoId) {
        return watchGateService.status(currentUserService.getCurrentUserId(), videoId);
    }

    /** Bu filmden kazanılan süre ve filmin süresi (oynatıcı açılınca gösterilir). */
    @GetMapping("/{videoId}")
    public WatchTimeService.Credit status(@PathVariable Long videoId) {
        return watchTimeService.status(currentUserService.getCurrentUserId(), videoId);
    }

    @PostMapping("/{videoId}")
    public WatchTimeService.Credit beat(@PathVariable Long videoId, @Valid @RequestBody BeatRequest request) {
        return watchTimeService.credit(currentUserService.getCurrentUserId(), videoId, request.seconds());
    }

    /** seconds: son gönderimden bu yana filmin ekranda gerçekten oynadığı süre. */
    public record BeatRequest(
            @NotNull(message = "Süre zorunludur.")
            @Min(value = 1, message = "Süre en az 1 saniye olmalıdır.")
            @Max(value = 3600, message = "Süre çok büyük.")
            Long seconds) {}
}
