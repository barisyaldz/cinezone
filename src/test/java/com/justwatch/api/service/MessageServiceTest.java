package com.justwatch.api.service;

import com.justwatch.api.dto.ConversationDto;
import com.justwatch.api.dto.MessageDto;
import com.justwatch.api.model.Message;
import com.justwatch.api.model.User;
import com.justwatch.api.model.UserBlock;
import com.justwatch.api.repository.MessageRepository;
import com.justwatch.api.repository.UserBlockRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Özel mesajlaşma.
 *
 * En kritik nokta YETKI: mesaj silme "yumuşak silme"dir, yani satır tabloda
 * kalır ve sadece silen tarafın görünümünden kalkar. Üçüncü bir kullanıcının
 * bu ucu çağırabilmesi, başkasının mesajını karşı taraftan gizlemesi
 * anlamına gelir. İkinci kritik nokta ENGELLEME: engelleyen kullanıcıya
 * mesaj gönderilememeli.
 */
@ExtendWith(MockitoExtension.class)
class MessageServiceTest {

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 2, 1, 10, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 2, 1, 11, 0);
    private static final LocalDateTime T3 = LocalDateTime.of(2026, 2, 1, 12, 0);

    @Mock private MessageRepository messageRepository;
    @Mock private UserBlockRepository userBlockRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;
    @Mock private ModerationService moderationService;

    @Mock private LiveUpdateService liveUpdateService;

    private final MutableClock clock = new MutableClock();
    private MessageService messageService;

    @BeforeEach
    void setUp() {
        messageService = new MessageService(messageRepository, userBlockRepository, userRepository,
                notificationService, moderationService, liveUpdateService, clock);
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-02-01T10:00:00Z");
        void advanceMillis(long ms) { now = now.plusMillis(ms); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Nested
    @DisplayName("sendMessage()")
    class SendMessage {

        @Test
        @DisplayName("kullanıcı kendine mesaj gönderemez ve hiçbir sorgu atılmaz")
        void cannotMessageSelf() {
            assertThatThrownBy(() -> messageService.sendMessage(7L, 7L, "merhaba"))
                    .isInstanceOf(RuntimeException.class);

            verifyNoInteractions(messageRepository, userRepository, userBlockRepository, notificationService);
        }

        @Test
        @DisplayName("var olmayan alıcıya mesaj kaydedilmez")
        void rejectsUnknownReceiver() {
            when(userRepository.existsById(99L)).thenReturn(false);

            assertThatThrownBy(() -> messageService.sendMessage(7L, 99L, "merhaba"))
                    .isInstanceOf(RuntimeException.class);

            verify(messageRepository, never()).save(any());
            verifyNoInteractions(notificationService);
        }

        @Test
        @DisplayName("YASAK: mesaj yasağı/timeout olan kullanıcı mesaj gönderemez")
        void sanctionedSenderCannotMessage() {
            doThrow(new com.justwatch.api.exception.ForbiddenException("Mesaj yasağı nedeniyle süresiz olarak mesaj gönderemezsin."))
                    .when(moderationService).requireCanMessage(7L);

            assertThatThrownBy(() -> messageService.sendMessage(7L, 99L, "merhaba"))
                    .isInstanceOf(com.justwatch.api.exception.ForbiddenException.class);

            verify(messageRepository, never()).save(any());
            verifyNoInteractions(notificationService);
        }

        @Test
        @DisplayName("YETKI: alıcı göndereni engellemişse mesaj gönderilemez")
        void blockedSenderCannotReachReceiver() {
            when(userRepository.existsById(99L)).thenReturn(true);
            // 99, 7'yi engellemiş.
            when(userBlockRepository.existsByBlockerIdAndBlockedId(99L, 7L)).thenReturn(true);

            assertThatThrownBy(() -> messageService.sendMessage(7L, 99L, "merhaba"))
                    .isInstanceOf(RuntimeException.class);

            verify(messageRepository, never()).save(any());
            verifyNoInteractions(notificationService);
        }

        @Test
        @DisplayName("engellediğim kişiye mesaj gönderemem; önce engeli kaldırmalıyım")
        void cannotMessageSomeoneIBlocked() {
            when(userRepository.existsById(99L)).thenReturn(true);
            when(userBlockRepository.existsByBlockerIdAndBlockedId(99L, 7L)).thenReturn(false);
            when(userBlockRepository.existsByBlockerIdAndBlockedId(7L, 99L)).thenReturn(true);

            assertThatThrownBy(() -> messageService.sendMessage(7L, 99L, "merhaba"))
                    .hasMessageContaining("engeli kaldırın");

            verify(messageRepository, never()).save(any(Message.class));
        }

        @Test
        @DisplayName("art arda 5 mesaj serbest, 6. mesaj 429; 2 sn sonra bir hak geri gelir; başka kişi etkilenmez")
        void burstIsAllowedThenThrottled() {
            when(userRepository.existsById(anyLong())).thenReturn(true);
            when(messageRepository.save(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));
            when(userRepository.findById(7L)).thenReturn(Optional.of(Fixtures.user(7L, "USER")));

            for (int i = 0; i < MessageService.BURST; i++) messageService.sendMessage(7L, 99L, "mesaj " + i);

            assertThatThrownBy(() -> messageService.sendMessage(7L, 99L, "fazla"))
                    .isInstanceOfSatisfying(com.justwatch.api.exception.TooManyRequestsException.class,
                            e -> assertThat(e.getRetryAfterSeconds()).isEqualTo(2));
            messageService.sendMessage(7L, 98L, "başka kişiye");

            clock.advanceMillis(MessageService.MIN_INTERVAL_MS);
            messageService.sendMessage(7L, 99L, "hak geldi");
            assertThatThrownBy(() -> messageService.sendMessage(7L, 99L, "yine fazla"))
                    .isInstanceOf(com.justwatch.api.exception.TooManyRequestsException.class);

            verify(messageRepository, times(MessageService.BURST + 2)).save(any(Message.class));
        }

        @Test
        @DisplayName("alıcının ve gönderenin açık sayfalarına anında haber gider")
        void bothSidesAreNotifiedLive() {
            when(userRepository.existsById(99L)).thenReturn(true);
            when(messageRepository.save(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));
            when(userRepository.findById(7L)).thenReturn(Optional.of(Fixtures.user(7L, "USER")));

            messageService.sendMessage(7L, 99L, "merhaba");

            verify(liveUpdateService).publish(99L, "message", 7L);
            verify(liveUpdateService).publish(7L, "message", 99L);
        }

        @Test
        @DisplayName("mesaj baştaki/sondaki boşluklardan arındırılır ve okunmamış başlar")
        void contentIsTrimmedAndStartsUnread() {
            when(userRepository.existsById(99L)).thenReturn(true);
            when(messageRepository.save(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));
            when(userRepository.findById(7L)).thenReturn(Optional.of(Fixtures.user(7L, "USER")));

            messageService.sendMessage(7L, 99L, "   merhaba   ");

            ArgumentCaptor<Message> saved = ArgumentCaptor.forClass(Message.class);
            verify(messageRepository).save(saved.capture());
            assertThat(saved.getValue().getContent()).isEqualTo("merhaba");
            assertThat(saved.getValue().getIsRead()).isFalse();
            assertThat(saved.getValue().getSenderId()).isEqualTo(7L);
            assertThat(saved.getValue().getReceiverId()).isEqualTo(99L);
        }

        @Test
        @DisplayName("alıcıya bildirim gider ve bağlantı gönderenin sohbetini işaret eder")
        void receiverIsNotifiedWithALinkToTheSenderConversation() {
            when(userRepository.existsById(99L)).thenReturn(true);
            when(messageRepository.save(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));
            User sender = Fixtures.user(7L, "USER");
            sender.setDisplayName("Ahmet");
            when(userRepository.findById(7L)).thenReturn(Optional.of(sender));

            messageService.sendMessage(7L, 99L, "merhaba");

            verify(notificationService).createOrRefresh(
                    eq(99L), eq("NEW_MESSAGE"), contains("Ahmet"), eq("merhaba"), any(), eq("/messages/7"));
        }

        @Test
        @DisplayName("uzun mesajın bildirim önizlemesi 80 karakterde kesilir")
        void longPreviewIsTruncated() {
            when(userRepository.existsById(99L)).thenReturn(true);
            when(messageRepository.save(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));
            when(userRepository.findById(7L)).thenReturn(Optional.of(Fixtures.user(7L, "USER")));
            String longText = "a".repeat(200);

            messageService.sendMessage(7L, 99L, longText);

            ArgumentCaptor<String> preview = ArgumentCaptor.forClass(String.class);
            verify(notificationService).createOrRefresh(anyLong(), anyString(), anyString(), preview.capture(), any(), anyString());
            assertThat(preview.getValue()).hasSize(81).endsWith("…");
        }

        @Test
        @DisplayName("gönderen bulunamasa bile mesaj gider, bildirimde nötr ad kullanılır")
        void unknownSenderStillDelivers() {
            when(userRepository.existsById(99L)).thenReturn(true);
            when(messageRepository.save(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));
            when(userRepository.findById(7L)).thenReturn(Optional.empty());

            MessageDto dto = messageService.sendMessage(7L, 99L, "merhaba");

            assertThat(dto.getSenderDisplayName()).isNull();
            verify(notificationService).createOrRefresh(anyLong(), anyString(), contains("Biri"), anyString(), any(), anyString());
        }
    }

    @Nested
    @DisplayName("deleteMessage() - yumuşak silme yetkisi")
    class DeleteMessage {

        @Test
        @DisplayName("gönderen silince yalnızca gönderen tarafında gizlenir, satır durur")
        void senderDeleteHidesOnlyTheSenderSide() {
            Message m = Fixtures.message(1L, 7L, 99L, "merhaba", T1);
            when(messageRepository.findById(1L)).thenReturn(Optional.of(m));

            messageService.deleteMessage(1L, 7L);

            assertThat(m.getIsDeletedBySender()).isTrue();
            assertThat(m.getIsDeletedByReceiver()).isFalse();
            verify(messageRepository).save(m);
        }

        @Test
        @DisplayName("alıcı silince yalnızca alıcı tarafında gizlenir")
        void receiverDeleteHidesOnlyTheReceiverSide() {
            Message m = Fixtures.message(1L, 7L, 99L, "merhaba", T1);
            when(messageRepository.findById(1L)).thenReturn(Optional.of(m));

            messageService.deleteMessage(1L, 99L);

            assertThat(m.getIsDeletedByReceiver()).isTrue();
            assertThat(m.getIsDeletedBySender()).isFalse();
            verify(messageRepository).save(m);
        }

        @Test
        @DisplayName("YETKI: sohbetin tarafı olmayan üçüncü kişi mesajı silemez")
        void strangerCannotDelete() {
            Message m = Fixtures.message(1L, 7L, 99L, "merhaba", T1);
            when(messageRepository.findById(1L)).thenReturn(Optional.of(m));

            assertThatThrownBy(() -> messageService.deleteMessage(1L, 1234L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("silme yetkiniz yok");

            assertThat(m.getIsDeletedBySender()).isFalse();
            assertThat(m.getIsDeletedByReceiver()).isFalse();
            verify(messageRepository, never()).save(any());
        }

        @Test
        @DisplayName("var olmayan mesaj için hata fırlatılır")
        void unknownMessageThrows() {
            when(messageRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> messageService.deleteMessage(404L, 7L))
                    .isInstanceOf(RuntimeException.class);

            verify(messageRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("getMessages()")
    class GetMessages {

        @Test
        @DisplayName("mesajlar eskiden yeniye sıralanır (sohbet akışı doğru okunur)")
        void messagesAreSortedOldestFirst() {
            when(messageRepository.findConversation(eq(7L), eq(99L), eq(Long.MAX_VALUE), any(Pageable.class)))
                    .thenReturn(List.of(
                            Fixtures.message(3L, 7L, 99L, "ucuncu", T3),
                            Fixtures.message(1L, 7L, 99L, "birinci", T1),
                            Fixtures.message(2L, 99L, 7L, "ikinci", T2)));
            when(userRepository.findAllById(any())).thenReturn(List.of(
                    Fixtures.user(7L, "USER"), Fixtures.user(99L, "USER")));

            assertThat(messageService.getMessages(7L, 99L, null))
                    .extracting(MessageDto::getContent)
                    .containsExactly("birinci", "ikinci", "ucuncu");
        }

        @Test
        @DisplayName("sohbet açılınca karşı taraftan gelenler okundu işaretlenir (tersi değil)")
        void opensConversationAndMarksIncomingAsRead() {
            when(messageRepository.findConversation(eq(7L), eq(99L), eq(Long.MAX_VALUE), any(Pageable.class)))
                    .thenReturn(List.of());
            when(userRepository.findAllById(any())).thenReturn(List.of());

            messageService.getMessages(7L, 99L, null);

            // senderId=99 (karşı taraf), receiverId=7 (ben): sadece BANA gelenler okundu sayılır.
            verify(messageRepository).markAsRead(99L, 7L);
        }

        @Test
        @DisplayName("isOwn bayrağı mesajı kimin yazdığına göre hesaplanır")
        void ownFlagReflectsAuthorship() {
            when(messageRepository.findConversation(eq(7L), eq(99L), eq(Long.MAX_VALUE), any(Pageable.class)))
                    .thenReturn(List.of(
                            Fixtures.message(1L, 7L, 99L, "benim", T1),
                            Fixtures.message(2L, 99L, 7L, "onun", T2)));
            when(userRepository.findAllById(any())).thenReturn(List.of(
                    Fixtures.user(7L, "USER"), Fixtures.user(99L, "USER")));

            assertThat(messageService.getMessages(7L, 99L, null))
                    .extracting(MessageDto::getIsOwn)
                    .containsExactly(true, false);
        }

        @Test
        @DisplayName("yeni okunan mesaj varsa gönderene 'okundu' gider ve mesaj bildirimi kapanır")
        void readReceiptIsSentOnlyWhenSomethingWasRead() {
            when(messageRepository.markAsRead(99L, 7L)).thenReturn(2, 0);

            messageService.getMessages(7L, 99L, null);
            messageService.getMessages(7L, 99L, null); // ikinci açılışta yeni bir şey yok

            verify(liveUpdateService, times(1)).publish(99L, "read", 7L);
            verify(notificationService, times(1)).markReadByLink(7L, "NEW_MESSAGE", "/messages/99");
        }

        @Test
        @DisplayName("eski mesajlar 50'şer, verilen mesajdan geriye doğru gelir ve okundu işaretlemez")
        void olderMessagesAreLoadedBeforeTheGivenId() {
            messageService.getMessages(7L, 99L, 120L);

            ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
            verify(messageRepository).findConversation(eq(7L), eq(99L), eq(120L), pageable.capture());
            assertThat(pageable.getValue().getPageSize()).isEqualTo(50);
            assertThat(pageable.getValue().getPageNumber()).isZero();
            verify(messageRepository, never()).markAsRead(anyLong(), anyLong());
        }
    }

    @Nested
    @DisplayName("typing()")
    class Typing {

        @Test
        @DisplayName("yazıyor bilgisi karşı tarafa gider")
        void typingReachesTheOtherSide() {
            messageService.typing(7L, 99L);
            verify(liveUpdateService).publish(99L, "typing", 7L);
        }

        @Test
        @DisplayName("engellenen kişi 'yazıyor' gönderemez")
        void blockedUserCannotSendTyping() {
            when(userBlockRepository.existsByBlockerIdAndBlockedId(99L, 7L)).thenReturn(true);
            messageService.typing(7L, 99L);
            verifyNoInteractions(liveUpdateService);
        }
    }

    @Nested
    @DisplayName("getConversations()")
    class GetConversations {

        @Test
        @DisplayName("uzun son mesaj önizlemesi 60 karakterde kesilir")
        void longPreviewIsTruncated() {
            stubConversations(Fixtures.message(1L, 99L, 7L, "b".repeat(120), T1));

            assertThat(messageService.getConversations(7L))
                    .singleElement()
                    .extracting(ConversationDto::getLastMessage)
                    .satisfies(p -> assertThat((String) p).hasSize(61).endsWith("…"));
        }

        @Test
        @DisplayName("okunmamış sayısı doğru sohbete yazılır, diğerleri sıfır kalır")
        void unreadCountsAreMappedPerPartner() {
            when(messageRepository.findLastMessagesPerConversation(7L)).thenReturn(List.of(
                    Fixtures.message(1L, 99L, 7L, "selam", T1),
                    Fixtures.message(2L, 55L, 7L, "merhaba", T2)));
            when(userRepository.findAllById(any())).thenReturn(List.of(
                    Fixtures.user(99L, "USER"), Fixtures.user(55L, "USER")));
            when(userBlockRepository.findByBlockerId(7L)).thenReturn(List.of());
            when(messageRepository.countUnreadPerSender(7L))
                    .thenReturn(List.<Object[]>of(new Object[]{99L, 3L}));

            assertThat(messageService.getConversations(7L))
                    .extracting(ConversationDto::getUserId, ConversationDto::getUnreadCount)
                    .containsExactly(org.assertj.core.groups.Tuple.tuple(99L, 3),
                                     org.assertj.core.groups.Tuple.tuple(55L, 0));
        }

        @Test
        @DisplayName("engellediğim kullanıcının sohbeti engellenmiş olarak işaretlenir")
        void blockedPartnerIsFlagged() {
            when(messageRepository.findLastMessagesPerConversation(7L))
                    .thenReturn(List.of(Fixtures.message(1L, 99L, 7L, "selam", T1)));
            when(userRepository.findAllById(any())).thenReturn(List.of(Fixtures.user(99L, "USER")));
            when(userBlockRepository.findByBlockerId(7L)).thenReturn(List.of(Fixtures.block(7L, 99L)));
            when(messageRepository.countUnreadPerSender(7L)).thenReturn(List.of());

            assertThat(messageService.getConversations(7L))
                    .singleElement()
                    .extracting(ConversationDto::isBlocked)
                    .isEqualTo(true);
        }

        @Test
        @DisplayName("yönetici rolündeki muhatap admin olarak işaretlenir (destek sohbeti ayırt edilir)")
        void adminPartnerIsFlagged() {
            when(messageRepository.findLastMessagesPerConversation(7L))
                    .thenReturn(List.of(Fixtures.message(1L, 99L, 7L, "selam", T1)));
            when(userRepository.findAllById(any())).thenReturn(List.of(Fixtures.user(99L, "SUPERADMIN")));
            when(userBlockRepository.findByBlockerId(7L)).thenReturn(List.of());
            when(messageRepository.countUnreadPerSender(7L)).thenReturn(List.of());

            assertThat(messageService.getConversations(7L))
                    .singleElement()
                    .extracting(ConversationDto::isAdmin)
                    .isEqualTo(true);
        }

        @Test
        @DisplayName("silinmiş kullanıcıyla olan sohbet listeden elenir, uç patlamaz")
        void conversationsWithDeletedUsersAreSkipped() {
            when(messageRepository.findLastMessagesPerConversation(7L))
                    .thenReturn(List.of(Fixtures.message(1L, 99L, 7L, "selam", T1)));
            when(userRepository.findAllById(any())).thenReturn(List.of());
            when(userBlockRepository.findByBlockerId(7L)).thenReturn(List.of());
            when(messageRepository.countUnreadPerSender(7L)).thenReturn(List.of());

            assertThat(messageService.getConversations(7L)).isEmpty();
        }

        @Test
        @DisplayName("muhatap, mesajı kimin yazdığından bağımsız olarak KARŞI taraftır")
        void partnerIsAlwaysTheOtherSide() {
            // Son mesajı ben yazmışım: muhatap alıcı olmalı.
            stubConversations(Fixtures.message(1L, 7L, 99L, "ben yazdım", T1));

            assertThat(messageService.getConversations(7L))
                    .singleElement()
                    .extracting(ConversationDto::getUserId)
                    .isEqualTo(99L);
        }

        private void stubConversations(Message last) {
            when(messageRepository.findLastMessagesPerConversation(7L)).thenReturn(List.of(last));
            when(userRepository.findAllById(any())).thenReturn(List.of(Fixtures.user(99L, "USER")));
            when(userBlockRepository.findByBlockerId(7L)).thenReturn(List.of());
            when(messageRepository.countUnreadPerSender(7L)).thenReturn(List.of());
        }
    }

    @Nested
    @DisplayName("engelleme")
    class Blocking {

        @Test
        @DisplayName("kullanıcı kendini engelleyemez")
        void cannotBlockSelf() {
            assertThatThrownBy(() -> messageService.blockUser(7L, 7L)).isInstanceOf(RuntimeException.class);

            verifyNoInteractions(userBlockRepository);
        }

        @Test
        @DisplayName("ilk engelleme kaydedilir")
        void firstBlockIsPersisted() {
            when(userBlockRepository.existsByBlockerIdAndBlockedId(7L, 99L)).thenReturn(false);

            messageService.blockUser(7L, 99L);

            ArgumentCaptor<UserBlock> saved = ArgumentCaptor.forClass(UserBlock.class);
            verify(userBlockRepository).save(saved.capture());
            assertThat(saved.getValue().getBlockerId()).isEqualTo(7L);
            assertThat(saved.getValue().getBlockedId()).isEqualTo(99L);
        }

        @Test
        @DisplayName("zaten engellenmiş kullanıcı için ikinci kayıt ATILMAZ")
        void blockingTwiceDoesNotDuplicate() {
            when(userBlockRepository.existsByBlockerIdAndBlockedId(7L, 99L)).thenReturn(true);

            messageService.blockUser(7L, 99L);

            verify(userBlockRepository, never()).save(any());
        }

        @Test
        @DisplayName("engel kaldırma yalnızca kendi engel kaydını siler")
        void unblockDeletesOwnRecord() {
            UserBlock block = Fixtures.block(7L, 99L);
            when(userBlockRepository.findByBlockerIdAndBlockedId(7L, 99L)).thenReturn(Optional.of(block));

            messageService.unblockUser(7L, 99L);

            verify(userBlockRepository).delete(block);
        }

        @Test
        @DisplayName("olmayan engeli kaldırmak hata vermez ve silme çağrılmaz")
        void unblockIsIdempotent() {
            when(userBlockRepository.findByBlockerIdAndBlockedId(7L, 99L)).thenReturn(Optional.empty());

            messageService.unblockUser(7L, 99L);

            verify(userBlockRepository, never()).delete(any());
        }
    }

    @Test
    @DisplayName("okunmamış sayacı silinmiş mesajları saymaz ve DB'de sayılır")
    void unreadCountExcludesDeletedAndIsCountedInTheDatabase() {
        when(messageRepository.countByReceiverIdAndIsReadFalseAndIsDeletedByReceiverFalse(7L)).thenReturn(4L);

        assertThat(messageService.getUnreadCount(7L)).isEqualTo(4L);
        verify(messageRepository, never()).findLastMessagesPerConversation(any());
    }

    @Test
    @DisplayName("engel sorgusu yön duyarlıdır: A'nin B'yi engellemesi B'nin A'yi engellemesi demek değildir")
    void blockLookupIsDirectional() {
        when(userBlockRepository.existsByBlockerIdAndBlockedId(7L, 99L)).thenReturn(true);
        when(userBlockRepository.existsByBlockerIdAndBlockedId(99L, 7L)).thenReturn(false);

        assertThat(messageService.isBlockedByMe(7L, 99L)).isTrue();
        assertThat(messageService.isBlockedByMe(99L, 7L)).isFalse();
    }
}
