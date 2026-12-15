package com.justwatch.api.repository;

import com.justwatch.api.model.WatchlistItem;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WatchlistRepository extends JpaRepository<WatchlistItem, Long> {

    org.springframework.data.domain.Page<WatchlistItem> findByUserId(Long userId, org.springframework.data.domain.Pageable pageable);

    List<WatchlistItem> findByUserIdOrderByCreatedAtDesc(Long userId);

    /** Kütüphane özeti gibi ilk N satırın yettiği yerlerde limit DB'de uygulanır. */
    List<WatchlistItem> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    boolean existsByUserIdAndVideoId(Long userId, Long videoId);

    void deleteByUserIdAndVideoId(Long userId, Long videoId);

    long countByUserId(Long userId);

    /** İzleme listesindeki belirli türdeki film sayısı (görev ilerlemesi). */
    @Query("select count(w) from WatchlistItem w, Video v where w.videoId = v.id and w.userId = :userId and lower(v.genre) like lower(concat('%', :genre, '%'))")
    long countByUserIdAndGenre(@Param("userId") Long userId, @Param("genre") String genre);
}
