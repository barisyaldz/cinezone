package com.justwatch.api.service;

import com.justwatch.api.exception.UnauthorizedException;
import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.AuditLogRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDate;

import static com.justwatch.api.service.AuditService.change;
import static com.justwatch.api.service.AuditService.detail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AuditServiceTest {

    @Autowired private AuditLogRepository repository;
    private final CurrentUserService currentUserService = mock(CurrentUserService.class);
    private AuditService service;
    private final User admin = Fixtures.user(2L, "ADMIN");
    private final User target = Fixtures.user(7L, "USER");

    @BeforeEach
    void setUp() {
        service = new AuditService(repository, currentUserService);
        when(currentUserService.getCurrentUser()).thenReturn(admin);
    }

    @Test
    @DisplayName("kim, kime, neyi yaptı ve neyin değiştiği okunur; değişmeyen alan yazılmaz")
    void recordsWhoDidWhat() {
        service.record(AuditAction.USER_ROLE, AuditTarget.user(target), change("Rol", "Kullanıcı", "Admin"),
                change("Ad", "Ada", "Ada"), detail("Not", null));

        var entry = service.search(null, null, null, null, null, null, 0, 10).getContent().get(0);
        assertThat(entry.actorName()).isEqualTo("User 2");
        assertThat(entry.actionLabel()).isEqualTo("Rol değiştirildi");
        assertThat(entry.targetLabel()).contains("user7@test.local");
        assertThat(entry.subjectUserId()).isEqualTo(7L);
        assertThat(entry.details()).containsExactly("Rol: Kullanıcı → Admin");
    }

    @Test
    @DisplayName("çok satırlı metin sahte ayrıntı satırı üretemez")
    void multilineValueStaysOnOneLine() {
        assertThat(detail("Yorum", "güzel\nRol: Admin")).isEqualTo("Yorum: güzel Rol: Admin");
    }

    @Test
    @DisplayName("grup, yönetici, etkilenen kullanıcı, metin ve tarihe göre süzülür")
    void filters() {
        service.record(AuditAction.VIDEO_DELETE, AuditTarget.of("VIDEO", 3L, "Matrix"));
        service.record(AuditAction.SANCTION_APPLY, AuditTarget.user(target), detail("Sebep", "hakaret"));
        LocalDate today = LocalDate.now();

        assertThat(service.search(AuditAction.Group.VIDEO, null, null, null, null, null, 0, 10)).hasSize(1);
        assertThat(service.search(null, 2L, null, null, null, null, 0, 10)).hasSize(2);
        assertThat(service.search(null, 99L, null, null, null, null, 0, 10)).isEmpty();
        assertThat(service.search(null, null, 7L, null, null, null, 0, 10)).hasSize(1);
        assertThat(service.search(null, null, null, "HAKARET".toLowerCase(), null, null, 0, 10)).hasSize(1);
        assertThat(service.search(null, null, null, "matr", today, today, 0, 10)).hasSize(1);
        assertThat(service.search(null, null, null, null, today.plusDays(1), null, 0, 10)).isEmpty();
        assertThat(service.filters().actors()).extracting(AuditService.Option::label).containsExactly("User 2");
    }

    @Test
    @DisplayName("oturum yoksa (zamanlanmış iş) işlem 'Sistem' adına yazılır")
    void systemActor() {
        when(currentUserService.getCurrentUser()).thenThrow(new UnauthorizedException("yok"));
        service.record(AuditAction.VIDEO_UPDATE, null);

        assertThat(repository.findAll().get(0).getActorName()).isEqualTo("Sistem");
    }
}
