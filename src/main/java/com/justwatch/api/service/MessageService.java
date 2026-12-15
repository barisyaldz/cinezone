package com.justwatch.api.service;

import org.springframework.beans.factory.annotation.Autowired;
import java.time.Clock;
import com.justwatch.api.exception.ForbiddenException;

import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.exception.TooManyRequestsException;

import com.justwatch.api.dto.ConversationDto;
import com.justwatch.api.dto.MessageDto;
import com.justwatch.api.model.Message;
import com.justwatch.api.model.User;
import com.justwatch.api.model.UserBlock;
import com.justwatch.api.repository.MessageRepository;
import com.justwatch.api.repository.UserBlockRepository;
import com.justwatch.api.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class MessageService {

    static final int PAGE_SIZE = 50;
    /** Aynı kişiye uzun vadede ortalama bu kadar sürede bir mesaj atılabilir. */
    static final long MIN_INTERVAL_MS = 2000;
    /** Beklemeden art arda atılabilen mesaj sayısı (kısa kısa yazmak doğal kullanım). */
    static final int BURST = 5;
    public static final String MESSAGE_COOLDOWN = "MESSAGE_COOLDOWN";

    private record Quota(double remaining, long at) {}

    /** "gönderen>alıcı" → kalan hak. Tek sunucu için yeterli. */
    private final ConcurrentHashMap<String, Quota> quotas = new ConcurrentHashMap<>();
    private final MessageRepository messageRepository;
    private final UserBlockRepository userBlockRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final ModerationService moderationService;
    private final LiveUpdateService liveUpdateService;
    private final Clock clock;

    @Autowired
    public MessageService(MessageRepository messageRepository,
                          UserBlockRepository userBlockRepository,
                          UserRepository userRepository,
                          NotificationService notificationService,
                          ModerationService moderationService,
                          LiveUpdateService liveUpdateService) {
        this(messageRepository, userBlockRepository, userRepository, notificationService, moderationService,
                liveUpdateService, Clock.systemDefaultZone());
    }

    MessageService(MessageRepository messageRepository,
                   UserBlockRepository userBlockRepository,
                   UserRepository userRepository,
                   NotificationService notificationService,
                   ModerationService moderationService,
                   LiveUpdateService liveUpdateService,
                   Clock clock) {
        this.messageRepository = messageRepository;
        this.userBlockRepository = userBlockRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.moderationService = moderationService;
        this.liveUpdateService = liveUpdateService;
        this.clock = clock;
    }

    public List<ConversationDto> getConversations(Long userId) {
        List<Message> lastMessages = messageRepository.findLastMessagesPerConversation(userId);

        Set<Long> partnerIds = new LinkedHashSet<>();
        for (Message m : lastMessages) {
            partnerIds.add(m.getSenderId().equals(userId) ? m.getReceiverId() : m.getSenderId());
        }

        Map<Long, User> users = new HashMap<>();
        for (User u : userRepository.findAllById(partnerIds)) {
            users.put(u.getId(), u);
        }

        Set<Long> blockedByMe = userBlockRepository.findByBlockerId(userId)
                .stream().map(UserBlock::getBlockedId).collect(Collectors.toSet());

        Map<Long, Long> unreadByUser = new HashMap<>();
        for (Object[] row : messageRepository.countUnreadPerSender(userId)) {
            unreadByUser.put((Long) row[0], (Long) row[1]);
        }

        List<ConversationDto> result = new ArrayList<>();
        for (Message m : lastMessages) {
            Long partnerId = m.getSenderId().equals(userId) ? m.getReceiverId() : m.getSenderId();
            User partner = users.get(partnerId);
            if (partner == null) continue;

            ConversationDto dto = new ConversationDto();
            dto.setUserId(partnerId);
            dto.setDisplayName(partner.getDisplayName());
            dto.setAvatarUrl(partner.getAvatarUrl());
            dto.setLastMessage(preview(m.getContent(), 60));
            dto.setLastMessageOwn(m.getSenderId().equals(userId));
            dto.setLastMessageRead(Boolean.TRUE.equals(m.getIsRead()));
            dto.setLastMessageAt(m.getCreatedAt());
            dto.setUnreadCount(unreadByUser.getOrDefault(partnerId, 0L).intValue());
            dto.setAdmin("ADMIN".equals(partner.getRole()) || "SUPERADMIN".equals(partner.getRole()));
            dto.setBlocked(blockedByMe.contains(partnerId));
            result.add(dto);
        }
        return result;
    }

    /**
     * Sohbetin en yeni {@link #PAGE_SIZE} mesajı; {@code beforeId} verilirse ondan eski olanlar.
     * En yeni sayfa istendiğinde karşı taraftan gelenler okundu sayılır.
     */
    @Transactional
    public List<MessageDto> getMessages(Long currentUserId, Long otherUserId, Long beforeId) {
        List<Message> messages = messageRepository.findConversation(currentUserId, otherUserId,
                beforeId == null ? Long.MAX_VALUE : beforeId, PageRequest.of(0, PAGE_SIZE));

        Set<Long> userIds = messages.stream()
                .flatMap(m -> Stream.of(m.getSenderId(), m.getReceiverId()))
                .collect(Collectors.toSet());
        Map<Long, User> users = new HashMap<>();
        for (User u : userRepository.findAllById(userIds)) {
            users.put(u.getId(), u);
        }

        if (beforeId == null && messageRepository.markAsRead(otherUserId, currentUserId) > 0) {
            notificationService.markReadByLink(currentUserId, "NEW_MESSAGE", "/messages/" + otherUserId);
            liveUpdateService.publish(otherUserId, "read", currentUserId);
        }

        return messages.stream()
                .map(m -> toDto(m, currentUserId, users))
                .sorted(Comparator.comparing(MessageDto::getId))
                .collect(Collectors.toList());
    }

    @Transactional
    public MessageDto sendMessage(Long senderId, Long receiverId, String content) {
        if (senderId.equals(receiverId)) throw new RuntimeException("Kendinize mesaj gönderemezsiniz");
        moderationService.requireCanMessage(senderId);

        if (!userRepository.existsById(receiverId)) throw new NotFoundException("Kullanıcı bulunamadı.");

        if (userBlockRepository.existsByBlockerIdAndBlockedId(receiverId, senderId)) {
            throw new RuntimeException("Bu kullanıcıya mesaj gönderemezsiniz");
        }
        if (userBlockRepository.existsByBlockerIdAndBlockedId(senderId, receiverId)) {
            throw new RuntimeException("Bu kullanıcıyı engellediniz. Mesaj göndermek için engeli kaldırın.");
        }
        throttle(senderId, receiverId);

        Message msg = new Message();
        msg.setSenderId(senderId);
        msg.setReceiverId(receiverId);
        msg.setContent(content.trim());
        msg.setIsRead(false);
        msg = messageRepository.save(msg);

        Map<Long, User> users = new HashMap<>();
        userRepository.findById(senderId).ifPresent(u -> users.put(u.getId(), u));

        User sender = users.get(senderId);
        String senderName = sender != null ? sender.getDisplayName() : "Biri";
        notificationService.createOrRefresh(
            receiverId,
            "NEW_MESSAGE",
            senderName + " size bir mesaj gönderdi",
            preview(msg.getContent(), 80),
            msg.getId(),
            "/messages/" + senderId
        );
        liveUpdateService.publish(receiverId, "message", senderId);
        liveUpdateService.publish(senderId, "message", receiverId); // gönderenin diğer sekmeleri

        return toDto(msg, senderId, users);
    }

    /** "Yazıyor…" bilgisi: saklanmaz, yalnız karşı tarafın açık sayfasına iletilir. */
    public void typing(Long userId, Long otherUserId) {
        if (userId.equals(otherUserId)
                || userBlockRepository.existsByBlockerIdAndBlockedId(otherUserId, userId)
                || userBlockRepository.existsByBlockerIdAndBlockedId(userId, otherUserId)) return;
        liveUpdateService.publish(otherUserId, "typing", userId);
    }

    @Transactional
    public void deleteMessage(Long messageId, Long userId) {
        Message msg = messageRepository.findById(messageId)
                .orElseThrow(() -> new NotFoundException("Mesaj bulunamadı."));

        if (msg.getSenderId().equals(userId)) {
            msg.setIsDeletedBySender(true);
        } else if (msg.getReceiverId().equals(userId)) {
            msg.setIsDeletedByReceiver(true);
        } else {
            throw new ForbiddenException("Bu mesajı silme yetkiniz yok.");
        }
        messageRepository.save(msg);
    }

    @Transactional
    public void blockUser(Long blockerId, Long blockedId) {
        if (blockerId.equals(blockedId)) throw new RuntimeException("Kendinizi engelleyemezsiniz");
        if (!userBlockRepository.existsByBlockerIdAndBlockedId(blockerId, blockedId)) {
            UserBlock block = new UserBlock();
            block.setBlockerId(blockerId);
            block.setBlockedId(blockedId);
            userBlockRepository.save(block);
        }
    }

    @Transactional
    public void unblockUser(Long blockerId, Long blockedId) {
        userBlockRepository.findByBlockerIdAndBlockedId(blockerId, blockedId)
                .ifPresent(userBlockRepository::delete);
    }

    public boolean isBlockedByMe(Long blockerId, Long blockedId) {
        return userBlockRepository.existsByBlockerIdAndBlockedId(blockerId, blockedId);
    }

    public long getUnreadCount(Long userId) {
        return messageRepository.countByReceiverIdAndIsReadFalseAndIsDeletedByReceiverFalse(userId);
    }

    /**
     * Gönderim sınırı: aynı kişiye art arda {@link #BURST} mesaj serbesttir, kullanılan hak
     * {@link #MIN_INTERVAL_MS} ms'de bir geri gelir (farklı kişiler birbirini etkilemez). Sohbet
     * puanı mesaj sayısından geldiği için bu, puanı seri mesajla şişirmeyi yavaşlatır. compute()
     * aynı anahtar için atomiktir: iki sekmeden eşzamanlı gönderim sınırı aşamaz.
     */
    private void throttle(Long senderId, Long receiverId) {
        long now = clock.millis();
        long[] waitMs = {0};
        quotas.compute(senderId + ">" + receiverId, (k, prev) -> {
            double left = prev == null ? BURST
                    : Math.min(BURST, prev.remaining() + (now - prev.at()) / (double) MIN_INTERVAL_MS);
            if (left < 1) {
                waitMs[0] = Math.max(1, (long) Math.ceil((1 - left) * MIN_INTERVAL_MS));
                return new Quota(left, now);
            }
            return new Quota(left - 1, now);
        });
        if (waitMs[0] > 0) {
            throw new TooManyRequestsException("Çok hızlı mesaj gönderiyorsun. Birkaç saniye bekle.",
                    MESSAGE_COOLDOWN, (waitMs[0] + 999) / 1000);
        }
        // Hakkı tamamen dolmuş kayıtlar işe yaramaz; harita sınırsız büyümesin.
        if (quotas.size() > 10_000) quotas.values().removeIf(v -> now - v.at() >= BURST * MIN_INTERVAL_MS);
    }

    /** Metni keser; emojiyi ortadan bölmez. */
    private static String preview(String text, int max) {
        if (text.length() <= max) return text;
        int end = Character.isHighSurrogate(text.charAt(max - 1)) ? max - 1 : max;
        return text.substring(0, end) + "…";
    }

    private MessageDto toDto(Message m, Long currentUserId, Map<Long, User> users) {
        MessageDto dto = new MessageDto();
        dto.setId(m.getId());
        dto.setSenderId(m.getSenderId());
        dto.setReceiverId(m.getReceiverId());
        dto.setContent(m.getContent());
        dto.setCreatedAt(m.getCreatedAt());
        dto.setIsRead(m.getIsRead());
        dto.setIsOwn(m.getSenderId().equals(currentUserId));
        User sender = users.get(m.getSenderId());
        if (sender != null) {
            dto.setSenderDisplayName(sender.getDisplayName());
            dto.setSenderAvatarUrl(sender.getAvatarUrl());
        }
        return dto;
    }
}
