package com.justwatch.api.service;

import com.justwatch.api.model.User;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.security.JWTUtil;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock private CurrentUserService currentUserService;
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private PasswordHistoryService passwordHistoryService;
    @Mock private JWTUtil jwtUtil;
    @Mock private AccountDeletionService accountDeletionService;
    @InjectMocks private ProfileService profileService;

    private final User user = Fixtures.user(7L, "USER");

    @Test
    @DisplayName("yeni token, şifre değişikliği damgalandıktan SONRA üretilir (yoksa kendisi de geçersiz olurdu)")
    void freshTokenIsIssuedAfterChange() {
        user.setPassword("hash");
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(passwordEncoder.matches("eski", "hash")).thenReturn(true);
        when(jwtUtil.createToken(user, false)).thenReturn("yeni-token");

        assertThat(profileService.changePassword("eski", "yenisifre")).isEqualTo("yeni-token");

        InOrder order = inOrder(passwordHistoryService, userRepository, jwtUtil);
        order.verify(passwordHistoryService).changePassword(user, "yenisifre");
        order.verify(userRepository).save(user);
        order.verify(jwtUtil).createToken(user, false);
    }

    @Test
    @DisplayName("mevcut şifre yanlışsa token verilmez")
    void wrongOldPasswordGivesNoToken() {
        user.setPassword("hash");
        when(currentUserService.getCurrentUser()).thenReturn(user);

        assertThatThrownBy(() -> profileService.changePassword("yanlis", "yenisifre"))
                .hasMessage("Mevcut şifreniz hatalı.");
        verify(jwtUtil, never()).createToken(any(), anyBoolean());
    }

    @Test
    @DisplayName("AVATAR: 'image/png' diye bildirilen HTML dosyası reddedilir")
    void htmlDisguisedAsImageIsRejected() {
        var file = new MockMultipartFile("file", "resim.html", "image/png",
                "<script>alert(1)</script>".getBytes());

        assertThatThrownBy(() -> profileService.uploadAvatarFile(file, "http://localhost"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Sadece JPEG, PNG");
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("HESAP SİLME: doğru şifreyle silinir, yanlış şifreyle silinmez")
    void deletingOwnAccountNeedsThePassword() {
        user.setPassword("hash");
        when(currentUserService.getCurrentUser()).thenReturn(user);

        assertThatThrownBy(() -> profileService.deleteAccount("yanlis")).hasMessage("Şifreniz hatalı.");
        verify(accountDeletionService, never()).delete(any());

        when(passwordEncoder.matches("dogru", "hash")).thenReturn(true);
        profileService.deleteAccount("dogru");
        verify(accountDeletionService).delete(user);
    }

    @Test
    @DisplayName("HESAP SİLME: site yöneticisi kendini silemez")
    void superadminCannotDeleteOwnAccount() {
        when(currentUserService.getCurrentUser()).thenReturn(Fixtures.user(1L, "SUPERADMIN"));

        assertThatThrownBy(() -> profileService.deleteAccount("dogru")).hasMessageContaining("Site yöneticisi");
        verify(accountDeletionService, never()).delete(any());
    }
}
