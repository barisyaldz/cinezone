package com.justwatch.api.service;

import com.justwatch.api.model.VideoRating;
import com.justwatch.api.repository.VideoRatingRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class VideoRatingService {

    private final VideoRatingRepository videoRatingRepository;
    private final WatchGateService watchGateService;

    public VideoRatingService(VideoRatingRepository videoRatingRepository, WatchGateService watchGateService) {
        this.videoRatingRepository = videoRatingRepository;
        this.watchGateService = watchGateService;
    }

  
    @Transactional
    public VideoRating rate(Long userId, Long videoId, Integer rating) {
        if (userId == null) {
            throw new RuntimeException("Kullanıcı bilgisi eksik.");
        }
        if (videoId == null) {
            throw new RuntimeException("Film bilgisi eksik.");
        }
        if (rating == null) {
            throw new RuntimeException("Puan zorunludur.");
        }
        if (rating < 1 || rating > 10) {
            throw new RuntimeException("Puan 1 ile 10 arasında olmalıdır.");
        }
        // Puan için filmden en az 20 dk gerçekten izlenmiş olmalı (ileri sarma sayılmaz).
        watchGateService.requireInteraction(userId, videoId, "Puanlamak");

        VideoRating entity = videoRatingRepository.findByUserIdAndVideoId(userId, videoId)
                .orElseGet(VideoRating::new);

        entity.setUserId(userId);
        entity.setVideoId(videoId);
        entity.setRating(rating);
        entity.setUpdatedAt(Instant.now());

        return videoRatingRepository.save(entity);
    }
}
