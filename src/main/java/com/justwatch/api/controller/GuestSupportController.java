package com.justwatch.api.controller;

import com.justwatch.api.dto.SupportDtos.CategoryDto;
import com.justwatch.api.model.SupportCategory;
import com.justwatch.api.security.ClientIpResolver;
import com.justwatch.api.service.SupportService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Giriş sayfasındaki destek düğmesi. /api/auth/** herkese açık: hesabına giremeyen (banlı,
 * IP'si yasaklı) kullanıcı da e-posta + şifresiyle kimliğini kanıtlayıp talep açabilir.
 */
@RestController
@RequestMapping("/api/auth/support")
public class GuestSupportController {

    private final SupportService supportService;

    /** AuthController ile aynı ayar: proxy yoksa X-Forwarded-For'a güvenilmez. */
    @Value("${app.trust-proxy:false}")
    private boolean trustProxy;

    public GuestSupportController(SupportService supportService) {
        this.supportService = supportService;
    }

    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        return supportService.categories();
    }

    @PostMapping("/tickets")
    public Map<String, Object> create(@Valid @RequestBody GuestTicketRequest request, HttpServletRequest http) {
        var detail = supportService.createTicketWithCredentials(request.email(), request.password(),
                request.category(), request.subject(), request.message(),
                ClientIpResolver.resolve(http, trustProxy));
        return Map.of("id", detail.ticket().id(),
                "message", "Talebiniz oluşturuldu. Yanıt e-posta adresinize de gönderilecek.");
    }

    public record GuestTicketRequest(
            @NotBlank(message = "E-posta boş olamaz.")
            String email,
            @NotBlank(message = "Şifre boş olamaz.")
            String password,
            @NotNull(message = "Lütfen bir destek türü seçin.")
            SupportCategory category,
            @NotBlank(message = "Konu boş olamaz.")
            @Size(min = 5, max = 120, message = "Konu 5-120 karakter arasında olmalıdır.")
            String subject,
            @NotBlank(message = "Mesaj boş olamaz.")
            @Size(min = 10, max = 2000, message = "Mesaj 10-2000 karakter arasında olmalıdır.")
            String message
    ) {}
}
