package com.justwatch.api.service;

import com.justwatch.api.dto.AdminUserDto;
import com.justwatch.api.exception.ForbiddenException;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Rol ve hesap durumu kuralları.
 *
 * Bu kurallar SESSIZ kırılır: yanlışlıkla ters çevrilen bir koşul hata vermez,
 * sadece olmaması gereken birine yetki verir. Derleyici yakalamaz, manuel
 * deneme de kolayca atlar. Bu yüzden her kural ayrı bir testle sabitlenmiştir.
 */
@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private VideoCommentRepository videoCommentRepository;
    @Mock private WatchHistoryRepository watchHistoryRepository;
    @Mock private VideoRepository videoRepository;
    @Mock private UserSanctionRepository userSanctionRepository;

    @Mock private AccountDeletionService accountDeletionService;

    @Mock private AuditService auditService;
    @InjectMocks private AdminUserService adminUserService;

    private static final long SUPERADMIN_ID = 1L;
    private static final long ADMIN_ID = 2L;
    private static final long USER_ID = 3L;

    private static User user(Long id, String role) {
        User u = new User();
        u.setId(id);
        u.setEmail("user" + id + "@test.local");
        u.setDisplayName("User " + id);
        u.setRole(role);
        u.setEnabled(true);
        return u;
    }

    private void given(User... users) {
        for (User u : users) {
            when(userRepository.findById(u.getId())).thenReturn(Optional.of(u));
        }
    }

    // ---------------------------------------------------------------- updateRole

    @Nested
    @DisplayName("updateRole")
    class UpdateRole {

        @Test
        @DisplayName("tanımsız rol reddedilir ve hiçbir sorgu atılmaz")
        void rejectsUnknownRole() {
            assertThatThrownBy(() -> adminUserService.updateRole(SUPERADMIN_ID, USER_ID, "ROOT"))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Geçersiz rol");

            verifyNoInteractions(userRepository);
        }

        @Test
        @DisplayName("SUPERADMIN'in rolü hiç kimse tarafından değiştirilemez")
        void superadminRoleIsImmutable() {
            User caller = user(SUPERADMIN_ID, "SUPERADMIN");
            User target = user(9L, "SUPERADMIN");
            given(caller, target);

            assertThatThrownBy(() -> adminUserService.updateRole(SUPERADMIN_ID, 9L, "USER"))
                    .hasMessageContaining("Site yöneticisinin rolü değiştirilemez");

            verify(userRepository, never()).save(any());
        }

        @Test
        @DisplayName("ADMIN, SUPERADMIN rolü veremez")
        void adminCannotGrantSuperadmin() {
            User caller = user(ADMIN_ID, "ADMIN");
            User target = user(USER_ID, "USER");
            given(caller, target);

            assertThatThrownBy(() -> adminUserService.updateRole(ADMIN_ID, USER_ID, "SUPERADMIN"))
                    .isInstanceOf(ForbiddenException.class);

            verify(userRepository, never()).save(any());
        }

        @Test
        @DisplayName("SUPERADMIN, SUPERADMIN rolü verebilir")
        void superadminCanGrantSuperadmin() {
            User caller = user(SUPERADMIN_ID, "SUPERADMIN");
            User target = user(USER_ID, "USER");
            given(caller, target);

            AdminUserDto dto = adminUserService.updateRole(SUPERADMIN_ID, USER_ID, "SUPERADMIN");

            assertThat(target.getRole()).isEqualTo("SUPERADMIN");
            assertThat(dto.getRole()).isEqualTo("SUPERADMIN");
            verify(userRepository).save(target);
        }

        @Test
        @DisplayName("ADMIN, başka bir ADMIN'i USER'a düşüremez")
        void adminCannotDemoteAdmin() {
            User caller = user(ADMIN_ID, "ADMIN");
            User target = user(4L, "ADMIN");
            given(caller, target);

            assertThatThrownBy(() -> adminUserService.updateRole(ADMIN_ID, 4L, "USER"))
                    .isInstanceOf(ForbiddenException.class);

            verify(userRepository, never()).save(any());
        }

        @Test
        @DisplayName("SUPERADMIN, ADMIN'i USER'a düşürebilir")
        void superadminCanDemoteAdmin() {
            User caller = user(SUPERADMIN_ID, "SUPERADMIN");
            User target = user(4L, "ADMIN");
            given(caller, target);

            adminUserService.updateRole(SUPERADMIN_ID, 4L, "USER");

            assertThat(target.getRole()).isEqualTo("USER");
            verify(userRepository).save(target);
        }

        @Test
        @DisplayName("ADMIN, normal kullanıcıyı ADMIN yapamaz")
        void adminCannotPromoteUser() {
            User caller = user(ADMIN_ID, "ADMIN");
            User target = user(USER_ID, "USER");
            given(caller, target);

            assertThatThrownBy(() -> adminUserService.updateRole(ADMIN_ID, USER_ID, "ADMIN"))
                    .isInstanceOf(ForbiddenException.class);

            assertThat(target.getRole()).isEqualTo("USER");
            verify(userRepository, never()).save(any());
        }

        @Test
        @DisplayName("SUPERADMIN, normal kullanıcıyı ADMIN yapabilir")
        void superadminCanPromoteUser() {
            User caller = user(SUPERADMIN_ID, "SUPERADMIN");
            User target = user(USER_ID, "USER");
            given(caller, target);

            adminUserService.updateRole(SUPERADMIN_ID, USER_ID, "ADMIN");

            assertThat(target.getRole()).isEqualTo("ADMIN");
            verify(userRepository).save(target);
        }
    }

    // -------------------------------------------------------------- updateStatus

    @Nested
    @DisplayName("updateStatus")
    class UpdateStatus {

        @Test
        @DisplayName("kullanıcı kendi hesabını devre dışı bırakamaz")
        void cannotDisableSelf() {
            assertThatThrownBy(() -> adminUserService.updateStatus(ADMIN_ID, ADMIN_ID, false))
                    .hasMessageContaining("Kendi hesabınızı");

            verifyNoInteractions(userRepository);
        }

        @Test
        @DisplayName("enabled değeri zorunludur")
        void requiresEnabledValue() {
            assertThatThrownBy(() -> adminUserService.updateStatus(ADMIN_ID, USER_ID, null))
                    .hasMessageContaining("Hesap durumu");
        }

        @Test
        @DisplayName("SUPERADMIN hesabı devre dışı bırakılamaz")
        void superadminCannotBeDisabled() {
            User caller = user(ADMIN_ID, "ADMIN");
            User target = user(SUPERADMIN_ID, "SUPERADMIN");
            given(caller, target);

            assertThatThrownBy(() -> adminUserService.updateStatus(ADMIN_ID, SUPERADMIN_ID, false))
                    .hasMessageContaining("Site yöneticisi hesabı devre dışı bırakılamaz");
        }

        @Test
        @DisplayName("ADMIN hesabını sadece SUPERADMIN devre dışı bırakabilir")
        void onlySuperadminDisablesAdmin() {
            User caller = user(ADMIN_ID, "ADMIN");
            User target = user(4L, "ADMIN");
            given(caller, target);

            assertThatThrownBy(() -> adminUserService.updateStatus(ADMIN_ID, 4L, false))
                    .hasMessageContaining("sadece site yöneticisi");
        }

        @Test
        @DisplayName("normal kullanıcı devre dışı bırakılabilir")
        void disablesRegularUser() {
            User caller = user(ADMIN_ID, "ADMIN");
            User target = user(USER_ID, "USER");
            given(caller, target);

            adminUserService.updateStatus(ADMIN_ID, USER_ID, false);

            assertThat(target.getEnabled()).isFalse();
            verify(userRepository).save(target);
        }
    }

    // ---------------------------------------------------------------- deleteUser

    @Nested
    @DisplayName("deleteUser")
    class DeleteUser {

        @Test
        @DisplayName("kullanıcı kendi hesabını silemez")
        void cannotDeleteSelf() {
            assertThatThrownBy(() -> adminUserService.deleteUser(ADMIN_ID, ADMIN_ID))
                    .hasMessageContaining("Kendi hesabınızı silemezsiniz");

            verifyNoInteractions(userRepository);
        }

        @Test
        @DisplayName("SUPERADMIN hesabı silinemez")
        void superadminCannotBeDeleted() {
            User caller = user(ADMIN_ID, "ADMIN");
            User target = user(SUPERADMIN_ID, "SUPERADMIN");
            given(caller, target);

            assertThatThrownBy(() -> adminUserService.deleteUser(ADMIN_ID, SUPERADMIN_ID))
                    .hasMessageContaining("Site yöneticisi hesabı silinemez");

            verifyNoInteractions(accountDeletionService);
        }

        @Test
        @DisplayName("ADMIN hesabını sadece SUPERADMIN silebilir")
        void onlySuperadminDeletesAdmin() {
            User caller = user(ADMIN_ID, "ADMIN");
            User target = user(4L, "ADMIN");
            given(caller, target);

            assertThatThrownBy(() -> adminUserService.deleteUser(ADMIN_ID, 4L))
                    .hasMessageContaining("sadece site yöneticisi silebilir");

            verifyNoInteractions(accountDeletionService);
        }

        @Test
        @DisplayName("silme işi ortak hesap silme servisine bırakılır (bkz. AccountDeletionServiceTest)")
        void delegatesToAccountDeletion() {
            User target = user(USER_ID, "USER");
            given(user(SUPERADMIN_ID, "SUPERADMIN"), target);

            adminUserService.deleteUser(SUPERADMIN_ID, USER_ID);

            verify(accountDeletionService).delete(target);
        }
    }
}
