package com.justwatch.api.repository;

import com.justwatch.api.model.VideoProgress;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VideoProgressRepository extends JpaRepository<VideoProgress, Long> {

    Optional<VideoProgress> findByUserIdAndVideoId(Long userId, Long videoId);

    List<VideoProgress> findByUserIdOrderByUpdatedAtDesc(Long userId);

    /** Çağıran zaten ilk N satırı kullanıyorsa limit DB'de uygulanır. */
    List<VideoProgress> findByUserIdOrderByUpdatedAtDesc(Long userId, Pageable pageable);

    /** Toplam izleme süresi: satırları çekmeden DB'de toplanır. */
    @Query("select coalesce(sum(p.positionSeconds), 0) from VideoProgress p where p.userId = ?1")
    long sumPositionSecondsByUserId(Long userId);

    /** İstatistik için sadece videoId kolonu yeter. */
    @Query("select distinct p.videoId from VideoProgress p where p.userId = ?1 and p.videoId is not null")
    List<Long> findDistinctVideoIdsByUserId(Long userId);

    void deleteByUserIdAndVideoId(Long userId, Long videoId);

}
