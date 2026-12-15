package com.justwatch.api.repository;

import com.justwatch.api.model.WatchHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WatchHistoryRepository extends JpaRepository<WatchHistory, Long> {

    Optional<WatchHistory> findByUserIdAndVideoId(Long userId, Long videoId);

    Page<WatchHistory> findByUserIdOrderByWatchedAtDesc(Long userId, Pageable pageable);

    List<WatchHistory> findByUserIdOrderByWatchedAtDesc(Long userId);

    void deleteByUserIdAndVideoId(Long userId, Long videoId);

    void deleteByUserId(Long userId);

    long countByUserId(Long userId);
}
