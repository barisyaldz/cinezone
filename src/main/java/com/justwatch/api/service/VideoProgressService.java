package com.justwatch.api.service;

import com.justwatch.api.model.VideoProgress;
import com.justwatch.api.repository.VideoProgressRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class VideoProgressService {

    private final VideoProgressRepository videoProgressRepository;

    public VideoProgressService(VideoProgressRepository videoProgressRepository) {
        this.videoProgressRepository = videoProgressRepository;
    }

   
    @Transactional
    public VideoProgress saveProgress(Long userId, Long videoId, Long positionSeconds, Long durationSeconds) {
        if (userId == null) {
            throw new RuntimeException("Kullanıcı bilgisi eksik.");
        }
        if (videoId == null) {
            throw new RuntimeException("Film bilgisi eksik.");
        }
        if (positionSeconds == null) {
            throw new RuntimeException("İzleme konumu eksik.");
        }

        VideoProgress progress = videoProgressRepository.findByUserIdAndVideoId(userId, videoId)
                .orElseGet(VideoProgress::new);

        progress.setUserId(userId);
        progress.setVideoId(videoId);
        progress.setPositionSeconds(positionSeconds);
        progress.setDurationSeconds(durationSeconds);
        progress.setUpdatedAt(Instant.now());

        return videoProgressRepository.save(progress);
    }

    
    public List<VideoProgress> getContinueWatching(Long userId) {
        if (userId == null) {
            throw new RuntimeException("Kullanıcı bilgisi eksik.");
        }
        return videoProgressRepository.findByUserIdOrderByUpdatedAtDesc(userId);
    }

    /**
     * Çağıran zaten ilk N satırı kullanıyorsa limit DB'de uygulanır;
     * kullanıcının tüm ilerleme geçmişi belleğe alınmaz.
     */
    public List<VideoProgress> getContinueWatching(Long userId, int limit) {
        if (userId == null) {
            throw new RuntimeException("Kullanıcı bilgisi eksik.");
        }
        if (limit <= 0) {
            return List.of();
        }
        return videoProgressRepository.findByUserIdOrderByUpdatedAtDesc(userId, PageRequest.of(0, limit));
    }

   
    @Transactional
    public void clearProgress(Long userId, Long videoId) {
        if (userId == null) {
            throw new RuntimeException("Kullanıcı bilgisi eksik.");
        }
        if (videoId == null) {
            throw new RuntimeException("Film bilgisi eksik.");
        }
        videoProgressRepository.deleteByUserIdAndVideoId(userId, videoId);
    }
}
