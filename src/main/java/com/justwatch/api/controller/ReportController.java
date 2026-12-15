package com.justwatch.api.controller;

import com.justwatch.api.dto.ReportSubmitDto;
import com.justwatch.api.model.User;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;
    private final CurrentUserService currentUserService;

    public ReportController(ReportService reportService, CurrentUserService currentUserService) {
        this.reportService = reportService;
        this.currentUserService = currentUserService;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> submit(@Valid @RequestBody ReportSubmitDto dto) {
        User user = currentUserService.getCurrentUser();
        reportService.submit(user.getId(), user.getEmail(), dto.getType(), dto.getTargetId(), dto.getMessage());
        return ResponseEntity.ok(Map.of("message", "Bildiriminiz iletildi. En kısa sürede incelenecektir."));
    }
}
