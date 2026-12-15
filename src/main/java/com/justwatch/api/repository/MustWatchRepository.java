package com.justwatch.api.repository;

import com.justwatch.api.model.MustWatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MustWatchRepository extends JpaRepository<MustWatch, Long> {

    org.springframework.data.domain.Page<MustWatch> findByUserId(Long userId, org.springframework.data.domain.Pageable pageable);

    List<MustWatch> findByUserIdOrderByCreatedAtDesc(Long userId);

    boolean existsByUserIdAndVideoId(Long userId, Long videoId);

    /** Görev ilerlemesi: "Mutlaka İzlemelisin" listesindeki film sayısı. */
    long countByUserId(Long userId);

    @Query("select count(m) from MustWatch m, Video v where m.videoId = v.id and m.userId = :userId " +
           "and lower(v.genre) like lower(concat('%', :genre, '%'))")
    long countByUserIdAndGenre(@Param("userId") Long userId, @Param("genre") String genre);

    @Modifying
    @Query("DELETE FROM MustWatch m WHERE m.userId = :userId AND m.videoId = :videoId")
    void deleteByUserIdAndVideoId(@Param("userId") Long userId, @Param("videoId") Long videoId);

    @Modifying
    @Query("DELETE FROM MustWatch m WHERE m.userId = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
