package com.justwatch.api.service;

import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.UserTag;
import com.justwatch.api.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TagServiceEquipTest {

    @Mock private TagRepository tagRepository;
    @Mock private UserTagRepository userTagRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;
    @Mock private QuestLevelRepository questLevelRepository;
    @Mock private AuditService auditService;
    @InjectMocks private TagService tagService;

    @Test
    @DisplayName("bir unvan kullanılınca öncekinin yerine geçer: kullanıcı başına tek unvan")
    void equipReplacesPrevious() {
        UserTag a = new UserTag(7L, 1L, null);
        a.setEquipped(true);
        UserTag b = new UserTag(7L, 2L, null);
        when(userTagRepository.findByUserIdOrderByAssignedAtAsc(7L)).thenReturn(List.of(a, b));

        tagService.equip(7L, 2L);

        assertThat(a.isEquipped()).isFalse();
        assertThat(b.isEquipped()).isTrue();
        verify(userTagRepository).saveAll(List.of(a, b));
    }

    @Test
    @DisplayName("sahip olunmayan unvan kullanılamaz")
    void cannotEquipUnownedTag() {
        when(userTagRepository.findByUserIdOrderByAssignedAtAsc(7L)).thenReturn(List.of(new UserTag(7L, 1L, null)));

        assertThatThrownBy(() -> tagService.equip(7L, 5L)).isInstanceOf(NotFoundException.class);
        verify(userTagRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("unvan bırakılınca hiçbiri kullanılmaz")
    void unequipClearsAll() {
        UserTag a = new UserTag(7L, 1L, null);
        a.setEquipped(true);
        when(userTagRepository.findByUserIdOrderByAssignedAtAsc(7L)).thenReturn(List.of(a));

        tagService.unequip(7L);

        assertThat(a.isEquipped()).isFalse();
    }
}
