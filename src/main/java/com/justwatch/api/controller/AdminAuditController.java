package com.justwatch.api.controller;

import com.justwatch.api.model.AuditAction;
import com.justwatch.api.service.AuditService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Yönetici işlem geçmişi. Yalnız SUPERADMIN okur (SecurityConfig): denetlenen kişiler kendi
 * denetim kayıtlarını izlememeli. Yazma ve silme ucu bilerek yoktur.
 */
@RestController
@RequestMapping("/api/admin/audit")
public class AdminAuditController {

    private final AuditService auditService;

    public AdminAuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public Page<AuditService.AuditDto> list(
            @RequestParam(required = false) AuditAction.Group group,
            @RequestParam(required = false) Long actorId,
            @RequestParam(required = false) Long subjectUserId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return auditService.search(group, actorId, subjectUserId, q, from, to, page, size);
    }

    @GetMapping("/filters")
    public AuditService.Filters filters() {
        return auditService.filters();
    }
}
