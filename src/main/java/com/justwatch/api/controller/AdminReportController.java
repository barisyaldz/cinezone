package com.justwatch.api.controller;

import com.justwatch.api.dto.ReportDto;
import com.justwatch.api.dto.ResolveReportDto;
import com.justwatch.api.model.User;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/reports")
public class AdminReportController {

    private final ReportService reportService;
    private final CurrentUserService currentUserService;

    public AdminReportController(ReportService reportService, CurrentUserService currentUserService) {
        this.reportService = reportService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public ResponseEntity<Page<ReportDto>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.list(status, page, size));
    }

    @GetMapping("/pending-count")
    public ResponseEntity<Map<String, Long>> pendingCount() {
        return ResponseEntity.ok(Map.of("count", reportService.pendingCount()));
    }

    @PatchMapping("/{reportId}/resolve")
    public ResponseEntity<ReportDto> resolve(
            @PathVariable Long reportId,
            @Valid @RequestBody ResolveReportDto dto) {
        User admin = currentUserService.getCurrentUser();
        return ResponseEntity.ok(reportService.resolve(admin.getId(), admin.getEmail(), reportId, dto.getResponseMessage()));
    }
}
