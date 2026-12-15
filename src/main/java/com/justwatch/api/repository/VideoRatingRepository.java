package com.justwatch.api.repository;

import com.justwatch.api.model.VideoRating;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VideoRatingRepository extends JpaRepository<VideoRating, Long> {

    org.springframework.data.domain.Page<VideoRating> findByUserId(Long userId, org.springframework.data.domain.Pageable pageable);

    @Query("select avg(r.rating) from VideoRating r where r.userId = ?1")
    Optional<Double> findAverageRatingByUserId(Long userId);

    Optional<VideoRating> findByUserIdAndVideoId(Long userId, Long videoId);

    long countByVideoId(Long videoId);

    /**
     * Ortalama rating'i döner.
     * VideoDetailService tarafında Optional olarak tüketildiği için Optional<Double> döndürür.
     */
    @Query("select avg(r.rating) from VideoRating r where r.videoId = ?1")
    Optional<Double> findAverageRatingByVideoId(Long videoId);

    /** Sayım için satırları belleğe almaya gerek yok. */
    long countByUserId(Long userId);

    /** Profil / kütüphane gibi yerlerde sadece ilk N satır çekilir. */
    List<VideoRating> findByUserIdOrderByUpdatedAtDesc(Long userId, Pageable pageable);

    /** Belirli türdeki filmlere verilen puan sayısı (görev ilerlemesi). */
    @Query("select count(r) from VideoRating r, Video v where r.videoId = v.id and r.userId = :userId and lower(v.genre) like lower(concat('%', :genre, '%'))")
    long countByUserIdAndGenre(@Param("userId") Long userId, @Param("genre") String genre);
}
