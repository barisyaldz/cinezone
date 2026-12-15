package com.justwatch.api.config;

import jakarta.servlet.DispatcherType;
import com.justwatch.api.security.JWTAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JWTAuthenticationFilter jwtAuthenticationFilter)
            throws Exception {

        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> { })
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Canlı kanal (SSE) kapanırken gelen iç yönlendirme: istek baştan yetkilendirildi.
                        .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                        // Public
                        .requestMatchers("/health").permitAll()	
                        .requestMatchers("/api/auth/**").permitAll()
                        // E-postadaki ban geri sayım görseli: adres HMAC imzalı, oturum gerekmez.
                        .requestMatchers(HttpMethod.GET, "/api/public/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/videos/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/videos/*/comments/*/replies").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/genres/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/trending/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/home/rows").permitAll()
                        //  existing public
                        .requestMatchers(HttpMethod.GET, "/api/users/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/media/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/avatars/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/reports").authenticated()
                        .requestMatchers("/api/me/must-watch/**").authenticated()
                        .requestMatchers("/api/me/notifications/**").authenticated()
                        // Sunucu hatası oturum hatası gibi görünmesin: hata yanıtı 401e dönüşüp kullanıcıyı atıyordu
                        .requestMatchers("/error").permitAll()
                        // Denetim kaydı: yalnız site yöneticisi (genel admin kuralından ÖNCE gelmeli)
                        .requestMatchers("/api/admin/audit/**", "/api/admin/audit").hasRole("SUPERADMIN")
                        // Sadece admin
                        .requestMatchers("/api/admin/**").hasAnyRole("ADMIN", "SUPERADMIN")
                        .requestMatchers("/api/tmdb/**").hasAnyRole("ADMIN", "SUPERADMIN")
                        // Giriş sonrası
                        .requestMatchers("/api/me/**").authenticated()
                        .anyRequest().authenticated()
                )
                /*
                 * Kimlik doğrulanmamış istek 401, doğrulanmış ama yetkisiz istek 403 döner.
                 *
                 * Varsayılan davranış ikisine de 403 veriyordu. Bu yanlıştı:
                 *  - HTTP semantiği ihlal ediliyordu (401 = kimlik yok/geçersiz),
                 *  - istemci tarafı "token süresi dolmuş" durumunu ayırt edemiyordu;
                 *    frontend'in otomatik çıkış mantığı 401'e bakıyor ve hiç tetiklenmiyordu.
                 */
                .exceptionHandling(ex -> ex.authenticationEntryPoint(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}