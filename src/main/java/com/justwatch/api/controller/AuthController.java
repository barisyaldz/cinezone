package com.justwatch.api.controller;

import com.justwatch.api.dto.AuthResponseDto;
import com.justwatch.api.dto.ForgotPasswordRequestDto;
import com.justwatch.api.dto.LoginRequestDto;
import com.justwatch.api.dto.RegisterRequestDto;
import com.justwatch.api.dto.ResetPasswordRequestDto;
import com.justwatch.api.dto.VerifyEmailCodeRequestDto;
import com.justwatch.api.service.LoginChallengeService;
import com.justwatch.api.service.UserService;
import com.justwatch.api.security.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final LoginChallengeService loginChallengeService;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    /**
     * Uygulamanın önünde güvenilen bir proxy varsa true yapılmalı.
     * Aksi halde X-Forwarded-For başlığı istemci tarafından uydurulabilir.
     */
    @Value("${app.trust-proxy:false}")
    private boolean trustProxy;

    public AuthController(UserService userService, LoginChallengeService loginChallengeService) {
        this.userService = userService;
        this.loginChallengeService = loginChallengeService;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> register(@Valid @RequestBody RegisterRequestDto registerRequest,
                                                        HttpServletRequest request) {
        userService.registerUser(registerRequest, ClientIpResolver.resolve(request, trustProxy));
        return ResponseEntity.ok(Map.of(
                "message", "Kayıt başarılı! Lütfen e-posta adresinizi kontrol edin ve hesabınızı doğrulayın."
        ));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDto> login(@Valid @RequestBody LoginRequestDto loginRequest,
                                                 HttpServletRequest request) {
        AuthResponseDto response = userService.authenticateUser(
                loginRequest,
                ClientIpResolver.resolve(request, trustProxy),
                request.getHeader("User-Agent"));
        return ResponseEntity.ok(response);
    }

    /** Yönetici girişinin ikinci adımı: e-postadaki kod. Yanıt, normal girişle aynıdır. */
    @PostMapping("/login/verify")
    public ResponseEntity<AuthResponseDto> verifyLogin(@Valid @RequestBody VerifyLoginRequest body,
                                                       HttpServletRequest request) {
        return ResponseEntity.ok(userService.completeTwoFactorLogin(body.challengeToken(), body.code(),
                ClientIpResolver.resolve(request, trustProxy), request.getHeader("User-Agent")));
    }

    /** Giriş kodunu yeniden gönderir. */
    @PostMapping("/login/resend")
    public ResponseEntity<AuthResponseDto.TwoFactorChallenge> resendLoginCode(@Valid @RequestBody ResendLoginRequest body) {
        return ResponseEntity.ok(loginChallengeService.resend(body.challengeToken()));
    }

    public record VerifyLoginRequest(
            @NotBlank(message = "Giriş bilgisi eksik. Lütfen yeniden giriş yapın.") String challengeToken,
            @NotNull(message = "Doğrulama kodunu girin.")
            @Pattern(regexp = "\\d{6}", message = "Doğrulama kodu 6 haneli olmalıdır.") String code) {}

    public record ResendLoginRequest(
            @NotBlank(message = "Giriş bilgisi eksik. Lütfen yeniden giriş yapın.") String challengeToken) {}

    @GetMapping(value = "/verify-email", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> verifyEmail(@RequestParam String token) {
        try {
            userService.verifyEmail(token);
            return ResponseEntity.ok(buildVerifyHtml(true, null));
        } catch (Exception e) {
            return ResponseEntity.ok(buildVerifyHtml(false, e.getMessage()));
        }
    }

    private String buildVerifyHtml(boolean success, String errorMsg) {
        String icon   = success ? "✓" : "✕";
        String iconBg = success ? "#22c55e" : "#ef4444";
        String title  = success ? "E-posta Doğrulandı!" : "Doğrulama Başarısız";
        String body   = success
                ? "Hesabınız başarıyla aktifleştirildi.<br>Bu pencereyi kapatıp uygulamadan giriş yapabilirsiniz."
                : (errorMsg != null ? errorMsg : "Geçersiz veya süresi dolmuş link.");

        return """
                <!DOCTYPE html>
                <html lang="tr">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <title>%s</title>
                  <style>
                    * { box-sizing: border-box; margin: 0; padding: 0; }
                    body { font-family: Arial, sans-serif; background: #0e0e1a; color: #fff;
                           min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 24px; }
                    .card { background: #1a1a2e; border-radius: 16px; padding: 48px 40px;
                            max-width: 480px; width: 100%%; text-align: center; }
                    .brand { color: #a78bfa; font-size: 20px; font-weight: 800; margin-bottom: 32px; }
                    .icon { width: 72px; height: 72px; border-radius: 50%%; background: %s;
                            display: flex; align-items: center; justify-content: center;
                            font-size: 36px; margin: 0 auto 24px; color: #fff; }
                    h1 { font-size: 24px; font-weight: 800; margin-bottom: 16px; }
                    p  { color: #8892aa; line-height: 1.7; }
                  </style>
                </head>
                <body>
                  <div class="card">
                    <div class="brand">Film Platformu</div>
                    <div class="icon">%s</div>
                    <h1>%s</h1>
                    <p>%s</p>
                  </div>
                </body>
                </html>
                """.formatted(title, iconBg, icon, title, body);
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Map<String, String>> verifyEmailByCode(
            @Valid @RequestBody VerifyEmailCodeRequestDto request) {
        userService.verifyEmailByCode(request.getEmail(), request.getCode());
        return ResponseEntity.ok(Map.of("message", "E-posta başarıyla doğrulandı! Giriş yapabilirsiniz."));
    }

    /**
     * Doğrulama mailini yeniden gönder.
     * POST /api/auth/resend-verification  { "email": "..." }
     */
    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, String>> resendVerification(
            @Valid @RequestBody ForgotPasswordRequestDto request) {
        userService.resendVerification(request.getEmail());
        return ResponseEntity.ok(Map.of("message", "Doğrulama e-postası gönderildi."));
    }

    /**
     * Şifre sıfırlama maili iste.
     * POST /api/auth/forgot-password  { "email": "..." }
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequestDto request) {
        userService.forgotPassword(request.getEmail());
        return ResponseEntity.ok(Map.of(
                "message", "Eğer bu e-posta kayıtlıysa şifre sıfırlama linki gönderildi."
        ));
    }

    @PostMapping("/verify-reset-code")
    public ResponseEntity<Map<String, String>> verifyResetCode(
            @Valid @RequestBody VerifyEmailCodeRequestDto request) {
        String resetToken = userService.verifyResetCode(request.getEmail(), request.getCode());
        return ResponseEntity.ok(Map.of("resetToken", resetToken));
    }

    /**
     * Yeni şifre belirle.
     * POST /api/auth/reset-password  { "token": "...", "newPassword": "..." }
     */
    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(
            @Valid @RequestBody ResetPasswordRequestDto request) {
        userService.resetPassword(request.getToken(), request.getNewPassword());
        return ResponseEntity.ok(Map.of("message", "Şifreniz başarıyla güncellendi. Şimdi giriş yapabilirsiniz."));
    }
}
