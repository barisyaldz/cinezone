package com.justwatch.api.security;

import com.justwatch.api.exception.UnauthorizedException;

import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.model.User;
import com.justwatch.api.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class CurrentUserService {

    /**
     * JWTAuthenticationFilter kimliği doğrularken User i zaten DB den yüklüyor ve
     * bu anahtarla isteğe koyuyor. Burada onu tekrar kullanırız; aksi halde her
     * istekte aynı kullanıcı iki kez sorgulanmış olurdu.
     */
    public static final String REQUEST_USER_ATTRIBUTE = "com.justwatch.api.currentUser";

    /** Bu isteğin oturumu açılırken ikinci adım geçildi mi (Boolean). */
    public static final String REQUEST_TWO_FACTOR_ATTRIBUTE = "com.justwatch.api.twoFactorPassed";

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public String getCurrentEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || authentication.getPrincipal() == null) {
            throw new UnauthorizedException("Bu işlem için giriş yapmalısınız.");
        }

        Object principal = authentication.getPrincipal();

        if (principal instanceof User user) {
            return user.getEmail();
        }

        if (principal instanceof String email && !email.isBlank()) {
            return email;
        }

        throw new UnauthorizedException("Bu işlem için giriş yapmalısınız.");
    }

    public User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || authentication.getPrincipal() == null) {
            throw new UnauthorizedException("Bu işlem için giriş yapmalısınız.");
        }

        Object principal = authentication.getPrincipal();

        if (principal instanceof User user) {
            return user;
        }

        if (principal instanceof String email && !email.isBlank()) {
            User cached = requestScopedUser(email);
            if (cached != null) {
                return cached;
            }

            return userRepository.findByEmail(email)
                    .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));
        }

        throw new UnauthorizedException("Bu işlem için giriş yapmalısınız.");
    }

    /** Aynı oturuma yeni token verilirken (şifre değişimi gibi) ikinci adım bilgisi korunur. */
    public boolean isCurrentSessionTwoFactorPassed() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                && Boolean.TRUE.equals(attributes.getRequest().getAttribute(REQUEST_TWO_FACTOR_ATTRIBUTE));
    }

    public Long getCurrentUserId() {
        return getCurrentUser().getId();
    }

    /**
     * Bu istekte filtrenin yüklediği User. İstek bağlamı yoksa (zamanlanmış görev,
     * async is parçacığı) null döner ve çağıran DB ye düşer.
     *
     * Dönen nesne detached: değiştiren kod save() çağırmak zorundadır. Projede
     * kullanıcıyı değiştiren tüm yerler zaten explicit save() kullanıyor.
     */
    private static User requestScopedUser(String email) {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            return null;
        }

        Object cached = servletAttributes.getRequest().getAttribute(REQUEST_USER_ATTRIBUTE);
        if (cached instanceof User user && email.equals(user.getEmail())) {
            return user;
        }
        return null;
    }
}
