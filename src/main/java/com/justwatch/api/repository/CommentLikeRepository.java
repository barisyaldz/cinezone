package com.justwatch.api.repository;

import com.justwatch.api.model.CommentLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

@Repository
public interface CommentLikeRepository extends JpaRepository<CommentLike, Long> {

    boolean existsByUserIdAndCommentId(Long userId, Long commentId);

    void deleteByUserIdAndCommentId(Long userId, Long commentId);

    long countByCommentId(Long commentId);

    @Query("SELECT cl.commentId FROM CommentLike cl WHERE cl.userId = :userId AND cl.commentId IN :commentIds")
    Set<Long> findLikedCommentIdsByUserIdAndCommentIdIn(@Param("userId") Long userId, @Param("commentIds") List<Long> commentIds);

    /**
     * Bir sayfadaki tüm yorumların beğeni sayısı tek sorguda.
     * Yorum başına countByCommentId çağırmak N+1 üretiyordu.
     * Dönen her satır: [commentId, count]
     */
    @Query("SELECT cl.commentId, COUNT(cl) FROM CommentLike cl " +
           "WHERE cl.commentId IN :commentIds GROUP BY cl.commentId")
    List<Object[]> countByCommentIdIn(@Param("commentIds") List<Long> commentIds);

    @Modifying
    @Query("DELETE FROM CommentLike cl WHERE cl.commentId IN :commentIds")
    void deleteByCommentIdIn(@Param("commentIds") List<Long> commentIds);
}
