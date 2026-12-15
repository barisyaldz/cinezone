package com.justwatch.api.service;

import com.justwatch.api.exception.ForbiddenException;
import com.justwatch.api.model.*;
import com.justwatch.api.repository.StaffRoleRepository;
import com.justwatch.api.repository.StaffSupportCategoryRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.UserStaffRoleRepository;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Ekip unvanları: yalnız site yöneticisi yönetir, yalnız ekip üyelerine verilir,
 * bir kişinin baktığı kategoriler unvanlarının birleşimidir.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StaffRoleServiceTest {

    @Mock private StaffRoleRepository roleRepository;
    @Mock private UserStaffRoleRepository assignmentRepository;
    @Mock private UserRepository userRepository;
    @Mock private StaffSupportCategoryRepository legacyCategoryRepository;
    @Mock private AuditService auditService;
    @InjectMocks private StaffRoleService service;

    private final User superAdmin = Fixtures.user(1L, "SUPERADMIN");
    private final User admin = Fixtures.user(2L, "ADMIN");
    private final User customer = Fixtures.user(10L, "USER");

    private StaffRole moderation;
    private StaffRole payment;

    @BeforeEach
    void setUp() {
        for (User u : List.of(superAdmin, admin, customer)) {
            when(userRepository.findById(u.getId())).thenReturn(Optional.of(u));
        }
        moderation = new StaffRole("Moderasyon Ekibi", "#ef4444", "🔨", List.of(SupportCategory.BAN_APPEAL, SupportCategory.COMMUNITY));
        moderation.setId(5L);
        payment = new StaffRole("Ödeme Ekibi", "#10b981", "💳", List.of(SupportCategory.PAYMENT));
        payment.setId(6L);
        when(roleRepository.findAll()).thenReturn(List.of(moderation, payment));
        when(roleRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("kişinin baktığı kategoriler = unvanlarının birleşimi")
    void categoriesAreUnionOfRoles() {
        when(assignmentRepository.findByUserId(2L)).thenReturn(List.of(new UserStaffRole(2L, 5L), new UserStaffRole(2L, 6L)));
        when(roleRepository.findAllById(List.of(5L, 6L))).thenReturn(List.of(moderation, payment));

        assertThat(service.categoriesOf(admin))
                .containsExactlyInAnyOrder(SupportCategory.BAN_APPEAL, SupportCategory.COMMUNITY, SupportCategory.PAYMENT);
        assertThat(service.teamLabel(2L, SupportCategory.PAYMENT)).contains("Ödeme Ekibi");
    }

    @Test
    @DisplayName("rolü USER olan kişinin eski unvanı hiçbir kategoriye baktırmaz")
    void demotedUserHasNoCategories() {
        when(assignmentRepository.findByUserId(10L)).thenReturn(List.of(new UserStaffRole(10L, 5L)));

        assertThat(service.categoriesOf(customer)).isEmpty();
    }

    @Test
    @DisplayName("kategoriye bakan unvanların sahipleri bulunur")
    void findsHoldersOfCoveringRoles() {
        when(assignmentRepository.findByRoleIdIn(List.of(5L))).thenReturn(List.of(new UserStaffRole(2L, 5L)));

        assertThat(service.userIdsCovering(SupportCategory.BAN_APPEAL)).containsExactly(2L);
        assertThat(service.userIdsCovering(SupportCategory.TECHNICAL)).isEmpty();
    }

    @Test
    @DisplayName("unvanı yalnız site yöneticisi oluşturur")
    void onlySuperAdminCreates() {
        assertThatThrownBy(() -> service.create(2L, "Yeni Ekip", "#123456", null, List.of(SupportCategory.OTHER)))
                .isInstanceOf(ForbiddenException.class);
        verify(roleRepository, never()).save(any());
    }

    @Test
    @DisplayName("unvan en az bir kategoriye bakmalı, renk #rrggbb olmalı")
    void validatesInput() {
        assertThatThrownBy(() -> service.create(1L, "Yeni Ekip", "#123456", null, List.of()))
                .hasMessageContaining("en az bir");
        assertThatThrownBy(() -> service.create(1L, "Yeni Ekip", "kirmizi", null, List.of(SupportCategory.OTHER)))
                .hasMessageContaining("#rrggbb");
    }

    @Test
    @DisplayName("unvan normal kullanıcıya verilemez; site yöneticisine verilebilir")
    void rolesOnlyForStaff() {
        assertThatThrownBy(() -> service.setUserRoles(1L, 10L, List.of(5L)))
                .hasMessageContaining("yalnızca admin ve site yöneticilerine");

        when(roleRepository.findAllById(any())).thenReturn(List.of(moderation));
        service.setUserRoles(1L, 1L, List.of(5L));
        verify(assignmentRepository).deleteByUserId(1L);
        verify(assignmentRepository).saveAll(argThat(list -> list.iterator().next() instanceof UserStaffRole r && r.getRoleId() == 5L));
    }

    @Test
    @DisplayName("ilk açılışta eski kategori atamaları varsayılan unvanlara taşınır")
    void seedMigratesLegacyAssignments() {
        when(roleRepository.count()).thenReturn(0L);
        when(roleRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<StaffRole> roles = inv.getArgument(0);
            for (int i = 0; i < roles.size(); i++) roles.get(i).setId(100L + i);
            return roles;
        });
        when(legacyCategoryRepository.findAll()).thenReturn(List.of(new StaffSupportCategory(2L, SupportCategory.PAYMENT)));

        service.seedDefaults();

        ArgumentCaptor<UserStaffRole> saved = ArgumentCaptor.forClass(UserStaffRole.class);
        verify(assignmentRepository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(2L);
        assertThat(saved.getValue().getRoleId()).isEqualTo(102L); // "Ödeme Ekibi" listede 3. sırada
    }

    @Test
    @DisplayName("unvan tablosu doluysa ilk kurulum hiçbir şey yapmaz")
    void seedIsIdempotent() {
        when(roleRepository.count()).thenReturn(3L);

        service.seedDefaults();

        verify(roleRepository, never()).saveAll(anyList());
    }
}
