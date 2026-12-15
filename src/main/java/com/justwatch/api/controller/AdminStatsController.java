package com.justwatch.api.controller;

import com.justwatch.api.dto.AdminStatsDto;
import com.justwatch.api.dto.DataQualityDto;
import com.justwatch.api.service.AdminStatsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminStatsController {

    private final AdminStatsService adminStatsService;

    public AdminStatsController(AdminStatsService adminStatsService) {
        this.adminStatsService = adminStatsService;
    }

    @GetMapping("/stats")
    public ResponseEntity<AdminStatsDto> getStats() {
        return ResponseEntity.ok(adminStatsService.getStats());
    }

    @GetMapping("/stats/data-quality")
    public ResponseEntity<DataQualityDto> getDataQuality() {
        return ResponseEntity.ok(adminStatsService.getDataQuality());
    }
}
