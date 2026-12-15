package com.justwatch.api.service;

import com.justwatch.api.model.PasswordHistory;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.PasswordHistoryRepository;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Şifre tekrarı kuralı: yeni şifre ne mevcut şifre ne de geçmişteki herhangi
 * bir şifre olabilir. Geçmiş, özellik eklenmeden önceki kullanıcılar için boştur;
 * mevcut şifre kontrolü bu yüzden ayrıca yapılır.
 */
@ExtendWith(MockitoExtension.class)
class PasswordHistoryServiceTest {

    @Mock private PasswordHistoryRepository repository;
    @Mock private PasswordEncoder passwordEncoder;
    @InjectMocks private PasswordHistoryService service;

    private User userWithPassword(String hash) {
        User u = Fixtures.user(1L, "USER");
        u.setPassword(hash);
        return u;
    }

    @Test
    @DisplayName("mevcut şifreyle aynı şifre reddedilir (geçmiş boş olsa bile)")
    void currentPasswordIsRejected() {
        User user = userWithPassword("hash-current");
        when(passwordEncoder.matches("ayni", "hash-current")).thenReturn(true);

        assertThatThrownBy(() -> service.changePassword(user, "ayni"))
                .hasMessageContaining("daha önce kullandınız");
        verify(repository, never()).save(any());
        assertThat(user.getPassword()).isEqualTo("hash-current");
    }

    @Test
    @DisplayName("geçmişteki herhangi bir şifre reddedilir")
    void oldPasswordIsRejected() {
        User user = userWithPassword("hash-current");
        when(passwordEncoder.matches("eski", "hash-current")).thenReturn(false);
        when(repository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(
                new PasswordHistory(1L, "hash-2"), new PasswordHistory(1L, "hash-1")));
        when(passwordEncoder.matches("eski", "hash-2")).thenReturn(false);
        when(passwordEncoder.matches("eski", "hash-1")).thenReturn(true);

        assertThatThrownBy(() -> service.changePassword(user, "eski"))
                .hasMessageContaining("daha önce kullandınız");
        assertThat(user.getPasswordChangedAt()).isNull();
    }

    @Test
    @DisplayName("yeni şifre: eski hash geçmişe yazılır, yeni hash ve tarih kullanıcıya konur")
    void newPasswordIsAcceptedAndOldOneArchived() {
        User user = userWithPassword("hash-current");
        when(passwordEncoder.matches("yepyeni", "hash-current")).thenReturn(false);
        when(repository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of());
        when(passwordEncoder.encode("yepyeni")).thenReturn("hash-new");

        service.changePassword(user, "yepyeni");

        ArgumentCaptor<PasswordHistory> saved = ArgumentCaptor.forClass(PasswordHistory.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("hash-current");
        assertThat(saved.getValue().getUserId()).isEqualTo(1L);
        assertThat(user.getPassword()).isEqualTo("hash-new");
        assertThat(user.getPasswordChangedAt()).isNotNull();
    }
}
