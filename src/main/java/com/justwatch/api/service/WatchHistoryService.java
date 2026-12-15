package com.justwatch.api.service;

import com.justwatch.api.model.WatchHistory;
import com.justwatch.api.repository.WatchHistoryRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class WatchHistoryService {

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final WatchHistoryRepository watchHistoryRepository;

    public WatchHistoryService(WatchHistoryRepository watchHistoryRepository) {
        this.watchHistoryRepository = watchHistoryRepository;
    }

    @Transactional
    public WatchHistory record(Long userId, Long videoId) {
        WatchHistory entry = watchHistoryRepository.findByUserIdAndVideoId(userId, videoId)
                .orElseGet(WatchHistory::new);

        entry.setUserId(userId);
        entry.setVideoId(videoId);
        entry.setWatchedAt(Instant.now());

        return watchHistoryRepository.save(entry);
    }

    public Page<WatchHistory> getHistory(Long userId, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        return watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(userId, PageRequest.of(safePage, safeSize));
    }

    public List<WatchHistory> getHistory(Long userId) {
        return watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(userId);
    }

    @Transactional
    public void deleteOne(Long userId, Long videoId) {
        watchHistoryRepository.deleteByUserIdAndVideoId(userId, videoId);
    }

    @Transactional
    public void deleteAll(Long userId) {
        watchHistoryRepository.deleteByUserId(userId);
    }
}
