package com.justwatch.api.repository;

import com.justwatch.api.model.LoginChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Sayaçlar koşullu UPDATE ile değişir (okuyup yazarak değil): aynı anda gönderilen yüzlerce
 * deneme sınırı aşamaz, aynı kod iki kez kullanılamaz.
 */
public interface LoginChallengeRepository extends JpaRepository<LoginChallenge, Long> {

    Optional<LoginChallenge> findByTokenHash(String tokenHash);

    long countByUserIdAndUsedFalseAndCreatedAtAfter(Long userId, LocalDateTime since);

    /** Bir deneme hakkı harcar; hak, süre ya da kayıt yoksa 0 döner. */
    @Transactional
    @Modifying
    @Query("update LoginChallenge c set c.attempts = c.attempts + 1 where c.id = :id and c.used = false "
            + "and c.attempts < :max and c.expiresAt > :now")
    int takeAttempt(@Param("id") Long id, @Param("max") int max, @Param("now") LocalDateTime now);

    @Transactional
    @Modifying
    @Query("update LoginChallenge c set c.used = true where c.id = :id and c.used = false")
    int markUsed(@Param("id") Long id);

    /** Yeni kodu yazar; bekleme süresi dolmadıysa ya da gönderim hakkı bittiyse 0 döner. */
    @Transactional
    @Modifying
    @Query("update LoginChallenge c set c.codeHash = :codeHash, c.lastSentAt = :now, c.expiresAt = :expiresAt, "
            + "c.sendCount = c.sendCount + 1 where c.id = :id and c.used = false and c.sendCount < :maxSends "
            + "and c.lastSentAt <= :sentBefore")
    int replaceCode(@Param("id") Long id, @Param("codeHash") String codeHash, @Param("now") LocalDateTime now,
                    @Param("expiresAt") LocalDateTime expiresAt, @Param("maxSends") int maxSends,
                    @Param("sentBefore") LocalDateTime sentBefore);

    @Transactional
    @Modifying
    @Query("delete from LoginChallenge c where c.userId = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Transactional
    @Modifying
    @Query("delete from LoginChallenge c where c.createdAt < :before")
    int deleteOlderThan(@Param("before") LocalDateTime before);
}
