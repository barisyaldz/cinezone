package com.justwatch.api.service;

import com.justwatch.api.model.VideoLike;
import com.justwatch.api.repository.VideoLikeRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;


@Service
public class VideoLikeService {

    private final VideoLikeRepository videoLikeRepository;
    private final WatchGateService watchGateService;

    public VideoLikeService(VideoLikeRepository videoLikeRepository, WatchGateService watchGateService) {
        this.videoLikeRepository = videoLikeRepository;
        this.watchGateService = watchGateService;
    }


    @Transactional
    public void like(Long userId, Long videoId) {
        if (userId == null) {
            throw new RuntimeException("Kullanıcı bilgisi eksik.");
        }
        if (videoId == null) {
            throw new RuntimeException("Film bilgisi eksik.");
        }

        if (videoLikeRepository.existsByUserIdAndVideoId(userId, videoId)) {
            return;
        }
        // Beğeni için filmden en az 20 dk gerçekten izlenmiş olmalı; beğeniyi geri almak serbest.
        watchGateService.requireInteraction(userId, videoId, "Beğenmek");

        VideoLike like = new VideoLike();
        like.setUserId(userId);
        like.setVideoId(videoId);

        videoLikeRepository.save(like);
    }

    @Transactional
    public void unlike(Long userId, Long videoId) {
        if (userId == null) {
            throw new RuntimeException("Kullanıcı bilgisi eksik.");
        }
        if (videoId == null) {
            throw new RuntimeException("Film bilgisi eksik.");
        }

        videoLikeRepository.deleteByUserIdAndVideoId(userId, videoId);
    }
}
