package com.justwatch.api.repository;

import java.util.Collection;
import com.justwatch.api.model.VideoComment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface VideoCommentRepository extends JpaRepository<VideoComment, Long> {

    Page<VideoComment> findByVideoIdOrderByCreatedAtDesc(Long videoId, Pageable pageable);

    Page<VideoComment> findByUserIdAndVideoIdOrderByCreatedAtDesc(Long userId, Long videoId, Pageable pageable);

    long countByVideoId(Long videoId);

    Page<VideoComment> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    long countByUserId(Long userId);

    Page<VideoComment> findByVideoIdAndParentIdIsNullOrderByCreatedAtDesc(Long videoId, Pageable pageable);

    boolean existsByUserIdAndVideoIdAndParentIdIsNull(Long userId, Long videoId);

    List<VideoComment> findByParentIdOrderByCreatedAtAsc(Long parentId);

    long countByParentId(Long parentId);

    /**
     * Bir sayfadaki tüm yorumların yanıt sayısı tek sorguda.
     * Önceden yanıtların tamamı (metinleri dahil) sadece saymak için çekiliyordu.
     * Dönen her satır: [parentId, count]
     */
    @Query("SELECT c.parentId, COUNT(c) FROM VideoComment c " +
           "WHERE c.parentId IN :parentIds GROUP BY c.parentId")
    List<Object[]> countRepliesByParentIdIn(@Param("parentIds") List<Long> parentIds);

    @Query("SELECT c.id FROM VideoComment c WHERE c.parentId IN :parentIds")
    List<Long> findIdsByParentIdIn(@Param("parentIds") Collection<Long> parentIds);

    // Sadece ID'leri çeker — is_edited kolonu olmadan güvenli
    @Query("SELECT c.id FROM VideoComment c WHERE c.userId = :userId")
    List<Long> findIdsByUserId(@Param("userId") Long userId);

    // Admin panel: id, videoId, comment, parentId, createdAt — is_edited yok
    @Query("SELECT c.id AS id, c.videoId AS videoId, c.comment AS comment, c.parentId AS parentId, c.createdAt AS createdAt FROM VideoComment c WHERE c.userId = :userId ORDER BY c.createdAt DESC")
    Page<CommentAdminView> findByUserIdForAdmin(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT c FROM VideoComment c WHERE " +
            "lower(c.comment) LIKE lower(concat('%', :query, '%')) OR " +
            "EXISTS (SELECT u FROM User u WHERE u.id = c.userId AND lower(u.email) LIKE lower(concat('%', :query, '%'))) OR " +
            "EXISTS (SELECT v FROM Video v WHERE v.id = c.videoId AND lower(v.title) LIKE lower(concat('%', :query, '%')))")
    Page<VideoComment> searchComments(@Param("query") String query, Pageable pageable);

    interface CommentAdminView {
        Long getId();
        Long getVideoId();
        String getComment();
        Long getParentId();
        LocalDateTime getCreatedAt();
    }

    /** Kullanıcının bu filme yazdığı ana yorum sayısı (film başına sınır için; yanıtlar hariç). */
    long countByUserIdAndVideoIdAndParentIdIsNull(Long userId, Long videoId);

    /**
     * Görev ilerlemesine sayılan yorumlar: yalnız ana yorumlar (yanıtlar sayılmaz) ve
     * gereksiz bulunmayanlar (low_quality null = kural öncesi yorum, geçerli sayılır).
     */
    @Query("select count(c) from VideoComment c where c.userId = :userId and c.parentId is null " +
           "and (c.lowQuality is null or c.lowQuality = false)")
    long countQuestComments(@Param("userId") Long userId);

    /** Belirli türdeki filmlere yapılan, göreve sayılan yorum sayısı. */
    @Query("select count(c) from VideoComment c, Video v where c.videoId = v.id and c.userId = :userId " +
           "and c.parentId is null and (c.lowQuality is null or c.lowQuality = false) " +
           "and lower(v.genre) like lower(concat('%', :genre, '%'))")
    long countQuestCommentsByGenre(@Param("userId") Long userId, @Param("genre") String genre);
}
