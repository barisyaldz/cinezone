package com.justwatch.api.service;

import java.time.LocalDateTime;
import com.justwatch.api.dto.NotificationDto;
import com.justwatch.api.model.Notification;
import com.justwatch.api.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final LiveUpdateService liveUpdateService;

    public NotificationService(NotificationRepository notificationRepository, LiveUpdateService liveUpdateService) {
        this.notificationRepository = notificationRepository;
        this.liveUpdateService = liveUpdateService;
    }

    public void create(Long userId, String type, String title, String message, Long relatedId) {
        create(userId, type, title, message, relatedId, null);
    }

    public void create(Long userId, String type, String title, String message, Long relatedId, String link) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message);
        n.setRelatedId(relatedId);
        n.setLink(link);
        n.setRead(false);
        notificationRepository.save(n);
        liveUpdateService.publish(userId, "notification", null);
    }

    /**
     * Aynı konudaki okunmamış bildirim varsa yenisini eklemek yerine onu günceller: arka arkaya
     * 20 mesaj yazan biri 20 değil tek bildirim üretir.
     */
    @Transactional
    public void createOrRefresh(Long userId, String type, String title, String message, Long relatedId, String link) {
        Notification existing = notificationRepository
                .findFirstByUserIdAndTypeAndLinkAndReadFalseOrderByIdDesc(userId, type, link).orElse(null);
        if (existing == null) {
            create(userId, type, title, message, relatedId, link);
            return;
        }
        existing.setTitle(title);
        existing.setMessage(message);
        existing.setRelatedId(relatedId);
        existing.setCreatedAt(LocalDateTime.now());
        notificationRepository.save(existing);
        liveUpdateService.publish(userId, "notification", null);
    }

    /** Konu zaten görüldü (örn. sohbet açıldı): ona ait bildirimler de okunmuş sayılır. */
    @Transactional
    public void markReadByLink(Long userId, String type, String link) {
        if (notificationRepository.markReadByTypeAndLink(userId, type, link) > 0) {
            liveUpdateService.publish(userId, "notification", null);
        }
    }

    /** Aynı bildirimi birçok kullanıcıya tek seferde yazar (örn. yeni görev duyurusu). */
    @Transactional
    public void createForUsers(java.util.Collection<Long> userIds, String type, String title, String message,
                               Long relatedId, String link) {
        java.util.List<Notification> batch = new java.util.ArrayList<>();
        for (Long userId : userIds) {
            Notification n = new Notification();
            n.setUserId(userId);
            n.setType(type);
            n.setTitle(title);
            n.setMessage(message);
            n.setRelatedId(relatedId);
            n.setLink(link);
            n.setRead(false);
            batch.add(n);
            if (batch.size() == 500) {
                notificationRepository.saveAll(batch);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) notificationRepository.saveAll(batch);
        userIds.forEach(id -> liveUpdateService.publish(id, "notification", null));
    }

    public Page<NotificationDto> getForUser(Long userId, int page, int size) {
        PageRequest pr = PageRequest.of(Math.max(page, 0), Math.min(size, 50));
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pr).map(this::toDto);
    }

    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markRead(Long userId, Long notificationId) {
        notificationRepository.findById(notificationId).ifPresent(n -> {
            if (n.getUserId().equals(userId)) {
                n.setRead(true);
                notificationRepository.save(n);
            }
        });
    }

    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.markAllReadByUserId(userId);
    }

    private NotificationDto toDto(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getTitle(),
                n.getMessage(), n.isRead(), n.getCreatedAt(), n.getRelatedId(), n.getLink());
    }
}
