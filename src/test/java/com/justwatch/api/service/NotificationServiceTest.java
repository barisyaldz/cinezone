package com.justwatch.api.service;

import com.justwatch.api.model.Notification;
import com.justwatch.api.repository.NotificationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private NotificationRepository notificationRepository;
    @Mock private LiveUpdateService liveUpdateService;
    @InjectMocks private NotificationService service;

    @Test
    @DisplayName("aynı sohbetten gelen yeni mesaj, okunmamış bildirimi günceller; ikincisini eklemez")
    void unreadNotificationIsRefreshed() {
        Notification existing = new Notification();
        existing.setMessage("ilk");
        when(notificationRepository.findFirstByUserIdAndTypeAndLinkAndReadFalseOrderByIdDesc(7L, "NEW_MESSAGE", "/messages/99"))
                .thenReturn(Optional.of(existing));

        service.createOrRefresh(7L, "NEW_MESSAGE", "Ahmet size bir mesaj gönderdi", "ikinci", 5L, "/messages/99");

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(1)).save(saved.capture());
        assertThat(saved.getValue()).isSameAs(existing);
        assertThat(existing.getMessage()).isEqualTo("ikinci");
        verify(liveUpdateService).publish(7L, "notification", null);
    }

    @Test
    @DisplayName("okunmamış bildirim yoksa yenisi eklenir")
    void newNotificationIsCreatedOtherwise() {
        when(notificationRepository.findFirstByUserIdAndTypeAndLinkAndReadFalseOrderByIdDesc(7L, "NEW_MESSAGE", "/messages/99"))
                .thenReturn(Optional.empty());

        service.createOrRefresh(7L, "NEW_MESSAGE", "başlık", "metin", 5L, "/messages/99");

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(7L);
        assertThat(saved.getValue().getLink()).isEqualTo("/messages/99");
    }
}
