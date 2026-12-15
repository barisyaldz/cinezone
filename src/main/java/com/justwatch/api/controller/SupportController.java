package com.justwatch.api.controller;

import com.justwatch.api.dto.SupportDtos.CategoryDto;
import com.justwatch.api.dto.SupportDtos.TicketDetailDto;
import com.justwatch.api.dto.SupportDtos.TicketDto;
import com.justwatch.api.model.SupportCategory;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.SupportService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Kullanıcının kendi destek talepleri. */
@RestController
@RequestMapping("/api/me/support")
public class SupportController {

    private final SupportService supportService;
    private final CurrentUserService currentUserService;

    public SupportController(SupportService supportService, CurrentUserService currentUserService) {
        this.supportService = supportService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        return supportService.categories();
    }

    @GetMapping("/tickets")
    public List<TicketDto> myTickets() {
        return supportService.myTickets(currentUserService.getCurrentUserId());
    }

    @GetMapping("/tickets/unread-count")
    public Map<String, Long> unreadCount() {
        return Map.of("count", supportService.myUnreadCount(currentUserService.getCurrentUserId()));
    }

    @PostMapping("/tickets")
    public TicketDetailDto create(@Valid @RequestBody CreateTicketRequest request) {
        return supportService.createTicket(currentUserService.getCurrentUserId(),
                request.category(), request.subject(), request.message());
    }

    @GetMapping("/tickets/{id}")
    public TicketDetailDto get(@PathVariable Long id) {
        return supportService.myTicket(currentUserService.getCurrentUserId(), id);
    }

    @PostMapping("/tickets/{id}/messages")
    public TicketDetailDto reply(@PathVariable Long id, @Valid @RequestBody ReplyRequest request) {
        return supportService.userReply(currentUserService.getCurrentUserId(), id, request.message());
    }

    @PostMapping("/tickets/{id}/close")
    public TicketDetailDto close(@PathVariable Long id) {
        return supportService.userClose(currentUserService.getCurrentUserId(), id);
    }

    public record CreateTicketRequest(
            @NotNull(message = "Lütfen bir destek türü seçin.")
            SupportCategory category,
            @NotBlank(message = "Konu boş olamaz.")
            @Size(min = 5, max = 120, message = "Konu 5-120 karakter arasında olmalıdır.")
            String subject,
            @NotBlank(message = "Mesaj boş olamaz.")
            @Size(min = 10, max = 2000, message = "Mesaj 10-2000 karakter arasında olmalıdır.")
            String message
    ) {}

    public record ReplyRequest(
            @NotBlank(message = "Mesaj boş olamaz.")
            @Size(min = 2, max = 2000, message = "Mesaj 2-2000 karakter arasında olmalıdır.")
            String message
    ) {}
}
