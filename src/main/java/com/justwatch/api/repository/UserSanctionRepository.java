package com.justwatch.api.repository;

import com.justwatch.api.model.UserSanction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface UserSanctionRepository extends JpaRepository<UserSanction, Long> {

    List<UserSanction> findByUserIdOrderByCreatedAtDesc(Long userId);

    /**
     * Admin "Yaptırımlar" sayfası. q küçük harfli arama metni ("" = hepsi);
     * activeOnly ise yalnız kaldırılmamış ve süresi dolmamış olanlar.
     */
    @Query("SELECT s FROM UserSanction s JOIN User u ON u.id = s.userId WHERE s.type IN :types " +
           "AND (:activeOnly = false OR (s.revokedAt IS NULL AND (s.expiresAt IS NULL OR s.expiresAt > :now))) " +
           "AND (:q = '' OR LOWER(u.displayName) LIKE CONCAT('%', :q, '%') OR LOWER(u.email) LIKE CONCAT('%', :q, '%')) " +
           "ORDER BY s.createdAt DESC")
    Page<UserSanction> search(@Param("types") Collection<String> types,
                              @Param("activeOnly") boolean activeOnly,
                              @Param("q") String q,
                              @Param("now") LocalDateTime now,
                              Pageable pageable);

    /** Kaldırılmamış ve süresi dolmamış, verilen türlerdeki yaptırımlar (en uzun süreli önce). */
    @Query("SELECT s FROM UserSanction s WHERE s.userId = :userId AND s.type IN :types " +
           "AND s.revokedAt IS NULL AND (s.expiresAt IS NULL OR s.expiresAt > :now) " +
           "ORDER BY s.expiresAt DESC NULLS FIRST")
    List<UserSanction> findActive(@Param("userId") Long userId,
                                  @Param("types") Collection<String> types,
                                  @Param("now") LocalDateTime now);

    /** Her istekte JWT filtresinde çalışır: tek EXISTS sorgusu. IP banı hesabın kendisini de yasaklar. */
    @Query("SELECT COUNT(s) > 0 FROM UserSanction s WHERE s.userId = :userId AND s.type IN ('BAN', 'IP_BAN') " +
           "AND s.revokedAt IS NULL AND (s.expiresAt IS NULL OR s.expiresAt > :now)")
    boolean isBanned(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    /** Bu adres kaldırılmamış bir IP banında mı? IP banı her zaman süresizdir. */
    @Query("SELECT COUNT(b) > 0 FROM BannedIp b JOIN UserSanction s ON s.id = b.sanctionId " +
           "WHERE b.ipAddress = :ip AND s.type = 'IP_BAN' AND s.revokedAt IS NULL")
    boolean isIpBanned(@Param("ip") String ip);

    /** Admin kullanıcı listesindeki "Banlı" rozeti için: verilen kullanıcılardan aktif banı olanlar. */
    @Query("SELECT DISTINCT s.userId FROM UserSanction s WHERE s.userId IN :userIds AND s.type IN ('BAN', 'IP_BAN') " +
           "AND s.revokedAt IS NULL AND (s.expiresAt IS NULL OR s.expiresAt > :now)")
    List<Long> findBannedUserIds(@Param("userIds") Collection<Long> userIds, @Param("now") LocalDateTime now);
}
