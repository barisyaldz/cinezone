package com.justwatch.api.service;

import com.justwatch.api.model.User;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.security.JWTUtil;
import org.springframework.stereotype.Service;

/** "Tüm cihazlardan çık": oturum sürümünü artırarak verilmiş bütün token'ları geçersiz kılar. */
@Service
public class SessionService {

    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final JWTUtil jwtUtil;
    private final LiveUpdateService liveUpdateService;
    private final LoginChallengeService loginChallengeService;

    public SessionService(CurrentUserService currentUserService, UserRepository userRepository, JWTUtil jwtUtil,
                          LiveUpdateService liveUpdateService, LoginChallengeService loginChallengeService) {
        this.currentUserService = currentUserService;
        this.userRepository = userRepository;
        this.jwtUtil = jwtUtil;
        this.liveUpdateService = liveUpdateService;
        this.loginChallengeService = loginChallengeService;
    }

    /** @return keepCurrent ise bu oturumun yeni token'ı, değilse null */
    public String revokeAll(boolean keepCurrent) {
        User user = currentUserService.getCurrentUser();
        userRepository.bumpTokenVersion(user.getId());
        loginChallengeService.clear(user.getId());
        liveUpdateService.disconnect(user.getId());
        if (!keepCurrent) return null;
        user.setTokenVersion(userRepository.findTokenVersion(user.getId()));
        return jwtUtil.createToken(user, currentUserService.isCurrentSessionTwoFactorPassed());
    }
}
