package com.justwatch.api.controller;

import com.justwatch.api.service.AdminUserActivityService;
import com.justwatch.api.service.AdminUserActivityService.FilmRow;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

/** Yönetici panelinde bir kullanıcının sitedeki etkinliği (ADMIN / SUPERADMIN; /api/admin/** kuralı). */
@RestController
@RequestMapping("/api/admin/users/{userId}/activity")
public class AdminUserActivityController {

    private final AdminUserActivityService service;

    public AdminUserActivityController(AdminUserActivityService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    public AdminUserActivityService.Summary summary(@PathVariable Long userId) {
        return service.summary(userId);
    }

    @GetMapping("/ratings")
    public Page<FilmRow> ratings(@PathVariable Long userId, @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "20") int size) {
        return service.ratings(userId, page, size);
    }

    @GetMapping("/likes")
    public Page<FilmRow> likes(@PathVariable Long userId, @RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "20") int size) {
        return service.likes(userId, page, size);
    }

    @GetMapping("/watchlist")
    public Page<FilmRow> watchlist(@PathVariable Long userId, @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        return service.watchlist(userId, page, size);
    }

    @GetMapping("/must-watch")
    public Page<FilmRow> mustWatch(@PathVariable Long userId, @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        return service.mustWatch(userId, page, size);
    }

    @GetMapping("/watch-time")
    public Page<FilmRow> watchTime(@PathVariable Long userId, @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        return service.watchTime(userId, page, size);
    }

    @GetMapping("/logins")
    public Page<AdminUserActivityService.LoginRow> logins(@PathVariable Long userId, @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        return service.logins(userId, page, size);
    }

    @GetMapping("/reports")
    public Page<AdminUserActivityService.ReportRow> reports(@PathVariable Long userId, @RequestParam(defaultValue = "0") int page,
                                                            @RequestParam(defaultValue = "20") int size) {
        return service.reports(userId, page, size);
    }
}
