package com.justwatch.api.repository;

import com.justwatch.api.model.Message;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {

    /** {@code beforeId}den eski mesajlar, yeniden eskiye. Sayfa numarası yerine id: arada yeni mesaj gelince kaymaz. */
    @Query("SELECT m FROM Message m WHERE m.id < :beforeId AND (" +
           "(m.senderId = :u1 AND m.receiverId = :u2 AND m.isDeletedBySender = false) OR " +
           " (m.senderId = :u2 AND m.receiverId = :u1 AND m.isDeletedByReceiver = false)) " +
           "ORDER BY m.id DESC")
    List<Message> findConversation(@Param("u1") Long u1, @Param("u2") Long u2,
                                   @Param("beforeId") Long beforeId, Pageable pageable);

    long countByReceiverIdAndIsReadFalseAndIsDeletedByReceiverFalse(Long receiverId);

    @Modifying
    @Query("UPDATE Message m SET m.isRead = true WHERE m.senderId = :senderId AND m.receiverId = :receiverId AND m.isRead = false")
    int markAsRead(@Param("senderId") Long senderId, @Param("receiverId") Long receiverId);

    @Query(value =
        "SELECT m.* FROM messages m " +
        "WHERE m.id IN (" +
        "  SELECT MAX(m2.id) FROM messages m2 " +
        "  WHERE (m2.sender_id = :userId AND m2.is_deleted_by_sender = false) " +
        "     OR (m2.receiver_id = :userId AND m2.is_deleted_by_receiver = false) " +
        "  GROUP BY LEAST(m2.sender_id, m2.receiver_id), GREATEST(m2.sender_id, m2.receiver_id)" +
        ") ORDER BY m.created_at DESC",
        nativeQuery = true)
    List<Message> findLastMessagesPerConversation(@Param("userId") Long userId);

    @Query("SELECT m.senderId, COUNT(m) FROM Message m WHERE m.receiverId = :receiverId AND m.isRead = false AND m.isDeletedByReceiver = false GROUP BY m.senderId")
    List<Object[]> countUnreadPerSender(@Param("receiverId") Long receiverId);

    /**
     * Karşılıklı sohbet edilen farklı kişi sayısı (görev ilerlemesi). Spam'e karşı:
     * karşı tarafın da bu kullanıcıya en az bir kez cevap yazmış olması gerekir ve
     * kullanıcıyı engellemiş kişiler sayılmaz. Rastgele kişilere tek yönlü mesaj atmak işe yaramaz.
     */
    @Query("SELECT COUNT(DISTINCT m.receiverId) FROM Message m WHERE m.senderId = :userId " +
           "AND EXISTS (SELECT 1 FROM Message r WHERE r.senderId = m.receiverId AND r.receiverId = :userId) " +
           "AND NOT EXISTS (SELECT 1 FROM UserBlock b WHERE b.blockerId = m.receiverId AND b.blockedId = :userId)")
    long countMutualConversationPartners(@Param("userId") Long userId);

    /**
     * Sohbet puanı için: kullanıcının KARŞILIKLI sohbetlerde gönderdiği mesaj sayısı (aynı
     * kurallar: karşı taraf en az bir kez cevap yazmış olmalı, kullanıcıyı engellememiş olmalı).
     * Hiç cevap vermeyen birine atılan mesajlar sayılmaz. Silinen mesajlar da sayılır; puan
     * mesaj silinerek geri alınamaz/kazanılamaz.
     */
    @Query("SELECT COUNT(m) FROM Message m WHERE m.senderId = :userId " +
           "AND EXISTS (SELECT 1 FROM Message r WHERE r.senderId = m.receiverId AND r.receiverId = :userId) " +
           "AND NOT EXISTS (SELECT 1 FROM UserBlock b WHERE b.blockerId = m.receiverId AND b.blockedId = :userId)")
    long countMutualMessagesSent(@Param("userId") Long userId);
}
