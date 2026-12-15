package com.justwatch.api.config;

import com.justwatch.api.model.AuditAction;
import com.justwatch.api.service.AuditService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Emniyet ağı: kendi işlem kaydını yazmayan bir yönetici ucu başarıyla çağrılırsa ayrıntısız kayıt
 * düşer. Yeni eklenen bir uçta AuditService.record() unutulsa bile işlem izsiz kalmaz.
 */
@Configuration
public class AuditFallbackConfig implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(AuditFallbackConfig.class);

    private final ObjectProvider<AuditService> auditService;

    public AuditFallbackConfig(ObjectProvider<AuditService> auditService) {
        this.auditService = auditService;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
                if ("GET".equals(request.getMethod()) || "HEAD".equals(request.getMethod())
                        || "OPTIONS".equals(request.getMethod()) || ex != null || response.getStatus() >= 400
                        || request.getAttribute(AuditService.REQUEST_AUDITED_ATTRIBUTE) != null) {
                    return;
                }
                try {
                    auditService.ifAvailable(s -> s.record(AuditAction.OTHER, null,
                            AuditService.detail("Adres", request.getMethod() + " " + request.getRequestURI())));
                } catch (RuntimeException e) {
                    log.error("İşlem kaydı yazılamadı: {} {}", request.getMethod(), request.getRequestURI(), e);
                }
            }
        }).addPathPatterns("/api/admin/**", "/api/tmdb/**");
    }
}
