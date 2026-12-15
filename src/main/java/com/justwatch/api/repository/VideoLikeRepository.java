package com.justwatch.api.repository;

import com.justwatch.api.model.VideoLike;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface VideoLikeRepository extends JpaRepository<VideoLike, Long> {

    org.springframework.data.domain.Page<VideoLike> findByUserId(Long userId, org.springframework.data.domain.Pageable pageable);

    boolean existsByUserIdAndVideoId(Long userId, Long videoId);

    void deleteByUserIdAndVideoId(Long userId, Long videoId);

    long countByVideoId(Long videoId);

    /** Sayım için beğeni satırlarını belleğe almaya gerek yok. */
    long countByUserId(Long userId);

    /** Kütüphane listesi için sadece son N videoId; tüm satırlar çekilmez. */
    @Query("select vl.videoId from VideoLike vl where vl.userId = ?1 order by vl.createdAt desc")
    List<Long> findVideoIdsByUserId(Long userId, Pageable pageable);

    @Query("select vl.videoId from VideoLike vl group by vl.videoId order by count(vl.id) desc")
    List<Long> findTopVideoIdsByLikeCount(Pageable pageable);

    @Query("select vl.videoId from VideoLike vl where vl.createdAt >= ?1 group by vl.videoId order by count(vl.id) desc")
    List<Long> findTopVideoIdsByLikeCountSince(Instant since, Pageable pageable);

    /** Belirli türdeki beğenilen film sayısı (görev ilerlemesi). */
    @Query("select count(l) from VideoLike l, Video v where l.videoId = v.id and l.userId = :userId and lower(v.genre) like lower(concat('%', :genre, '%'))")
    long countByUserIdAndGenre(@Param("userId") Long userId, @Param("genre") String genre);
}
