package com.justwatch.api.web;

import com.justwatch.api.controller.MeLoginHistoryController;
import com.justwatch.api.model.LoginHistory;
import com.justwatch.api.repository.LoginHistoryRepository;
import com.justwatch.api.security.CurrentUserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Giriş geçmişi")
class MeLoginHistoryControllerTest {

    @Test
    @DisplayName("yalnız oturumdaki kullanıcının girişleri, okunabilir cihaz adıyla döner")
    void returnsOwnLoginsWithReadableDevice() {
        LoginHistoryRepository repository = mock(LoginHistoryRepository.class);
        CurrentUserService currentUser = mock(CurrentUserService.class);
        when(currentUser.getCurrentUserId()).thenReturn(7L);
        when(repository.findByUserIdOrderByCreatedAtDesc(eq(7L), any())).thenReturn(List.of(
                new LoginHistory(7L, "10.0.0.1", "Yerel ağ", "Mozilla/5.0 (Windows NT 10.0) Chrome/140.0 Safari/537.36")));

        var logins = new MeLoginHistoryController(repository, currentUser).recent();

        assertThat(logins).singleElement().satisfies(l -> {
            assertThat(l.device()).isEqualTo("Chrome / Windows");
            assertThat(l.ipAddress()).isEqualTo("10.0.0.1");
        });
    }
}
