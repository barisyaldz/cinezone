package com.justwatch.api.security;

import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.model.User;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.UserSanctionRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Collections;

@Component
public class JWTAuthenticationFilter extends OncePerRequestFilter {

    private final JWTUtil jwtUtil;
    private final UserRepository userRepository;
    private final UserSanctionRepository sanctionRepository;

    /** AuthController ile aynı ayar: proxy yoksa X-Forwarded-For'a güvenilmez. */
    @Value("${app.trust-proxy:false}")
    private boolean trustProxy;

    @Value("${app.two-factor.enabled:true}")
    private boolean twoFactorEnabled = true;

    @Value("${app.two-factor.exempt-domain:}")
    private String twoFactorExemptDomain = "";

    public JWTAuthenticationFilter(JWTUtil jwtUtil, UserRepository userRepository,
                                   UserSanctionRepository sanctionRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
        this.sanctionRepository = sanctionRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authorizationHeader = request.getHeader("Authorization");

        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String token = authorizationHeader.substring(7);

            try {	
                if (jwtUtil.validateToken(token)) {
                    Claims claims = jwtUtil.getClaims(token);
                    String email = claims.getSubject();

                    User user = userRepository.findByEmail(email)
                            .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));

                    // Devre dışı ya da yasaklı (ban) hesabın elindeki token anonim sayılır:
                    // ban, token süresinin dolmasını beklemeden hemen etkili olur.
                    // Yasaklı IP'den gelen admin olmayan hesap da öyle (adminler IP banından muaf).
                    if (Boolean.FALSE.equals(user.getEnabled())
                            || sanctionRepository.isBanned(user.getId(), LocalDateTime.now())
                            || (!isStaff(user) && isIpBanned(request))
                            || issuedBeforePasswordChange(claims, user)
                            || isRevoked(claims, user)
                            || missesTwoFactor(claims, user)) {
                        filterChain.doFilter(request, response);
                        return;
                    }

                    // Aynı istekte tekrar sorgulanmasın diye User i isteğe ilişkilendir.
                    request.setAttribute(CurrentUserService.REQUEST_USER_ATTRIBUTE, user);
                    request.setAttribute(CurrentUserService.REQUEST_TWO_FACTOR_ATTRIBUTE, passedTwoFactor(claims));

                    UsernamePasswordAuthenticationToken authentication =	
                            new UsernamePasswordAuthenticationToken(
                                    user.getEmail(),
                                    null,
                                    Collections.singletonList(
                                            new SimpleGrantedAuthority("ROLE_" + user.getRole())
                                    )
                            );

                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (RuntimeException ex) {
                SecurityContextHolder.clearContext();
            }
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Şifre değişince eski token'lar geçersizdir: şifresini çaldıran kullanıcı onu değiştirdiğinde
     * saldırganın açık oturumu da kapanır. Token'daki tarih saniye hassasiyetinde olduğu için
     * karşılaştırma da saniyeyle yapılır; yoksa değişiklikten hemen sonra alınan yeni token da düşerdi.
     */
    private static boolean issuedBeforePasswordChange(Claims claims, User user) {
        if (user.getPasswordChangedAt() == null) return false;
        if (claims.getIssuedAt() == null) return true;
        return claims.getIssuedAt().toInstant().isBefore(user.getPasswordChangedAt()
                .truncatedTo(ChronoUnit.SECONDS).atZone(ZoneId.systemDefault()).toInstant());
    }

    /** "Tüm cihazlardan çık" denmiş: token daha eski bir oturum sürümüne ait. */
    private static boolean isRevoked(Claims claims, User user) {
        Object version = claims.get(JWTUtil.CLAIM_VERSION);
        int issued = version instanceof Number n ? n.intValue() : 0; // sürümden önceki token'lar
        return issued != user.getTokenVersion();
    }

    /**
     * Yönetici hesabı yalnız e-posta koduyla açılmış oturumda çalışır. Özellik gelmeden önceki token'lar
     * ve kullanıcıyken alınıp sonradan yönetici yapılan hesabın token'ı da kodla yeniden giriş ister.
     */
    private boolean missesTwoFactor(Claims claims, User user) {
        return TwoFactorPolicy.requiredFor(user, twoFactorEnabled, twoFactorExemptDomain) && !passedTwoFactor(claims);
    }

    private static boolean passedTwoFactor(Claims claims) {
        return Boolean.TRUE.equals(claims.get(JWTUtil.CLAIM_TWO_FACTOR));
    }

    private static boolean isStaff(User user) {
        return "ADMIN".equals(user.getRole()) || "SUPERADMIN".equals(user.getRole());
    }

    private boolean isIpBanned(HttpServletRequest request) {
        String ip = ClientIpResolver.resolve(request, trustProxy);
        return ip != null && sanctionRepository.isIpBanned(ip);
    }
}