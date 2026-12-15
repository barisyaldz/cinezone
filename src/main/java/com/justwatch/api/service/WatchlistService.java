package com.justwatch.api.service;

import com.justwatch.api.model.WatchlistItem;
import com.justwatch.api.repository.WatchlistRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class WatchlistService {

    private final WatchlistRepository watchlistRepository;

    public WatchlistService(WatchlistRepository watchlistRepository) {
        this.watchlistRepository = watchlistRepository;
    }


    @Transactional
    public void addToWatchlist(Long userId, Long videoId) {
        requireUserId(userId);
        requireVideoId(videoId);

        if (watchlistRepository.existsByUserIdAndVideoId(userId, videoId)) {
            return; // idempotent
        }

        WatchlistItem item = new WatchlistItem();
        item.setUserId(userId);
        item.setVideoId(videoId);

        watchlistRepository.save(item);
    }

   
    public List<WatchlistItem> getWatchlistByUserId(Long userId) {
        requireUserId(userId);
        return watchlistRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

   
    @Transactional
    public void removeFromWatchlist(Long userId, Long videoId) {
        requireUserId(userId);
        requireVideoId(videoId);
        watchlistRepository.deleteByUserIdAndVideoId(userId, videoId);
    }

    private void requireUserId(Long userId) {
        if (userId == null) {
            throw new RuntimeException("Kullanıcı bilgisi eksik.");
        }
    }

    private void requireVideoId(Long videoId) {
        if (videoId == null) {
            throw new RuntimeException("Film bilgisi eksik.");
        }
    }
}
