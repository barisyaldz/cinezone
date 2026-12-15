package com.justwatch.api.service;

import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class VideoRecommendationService {

    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 50;

    private final VideoRepository videoRepository;

    public VideoRecommendationService(VideoRepository videoRepository) {
        this.videoRepository = videoRepository;
    }

  
    public List<Video> getRecommendationsForUser(Long userId) {
        return getRecommendationsForUser(userId, DEFAULT_LIMIT);
    }

    public List<Video> getRecommendationsForUser(Long userId, int limit) {
        int safeLimit = normalizeLimit(limit, DEFAULT_LIMIT);
        return videoRepository.findRandomPublishable(null, PageRequest.of(0, safeLimit));
    }

   
    public List<Video> recommendSimilar(Long videoId, int limit) {
        if (videoId == null) {
            throw new RuntimeException("Film bilgisi eksik.");
        }

        int safeLimit = normalizeLimit(limit, DEFAULT_LIMIT);

        Video base = videoRepository.findById(videoId)
                .orElseThrow(() -> new NotFoundException("Film bulunamadı."));

        String genre = base.getGenre();
        if (genre == null || genre.isBlank()) {
            return videoRepository.findRandomPublishable(videoId, PageRequest.of(0, safeLimit));
        }

        // Filtreleme, karıştırma ve limit tek sorguda DB tarafında yapılır.
        List<Video> sameGenre = videoRepository.findRandomByGenre(
                genre.trim(), videoId, PageRequest.of(0, safeLimit));

        // Tür eşleşmesi yoksa katalogdan rastgele doldur.
        return sameGenre.isEmpty()
                ? videoRepository.findRandomPublishable(videoId, PageRequest.of(0, safeLimit))
                : sameGenre;
    }

    private int normalizeLimit(int limit, int defaultLimit) {
        int safe = limit <= 0 ? defaultLimit : limit;
        return Math.min(safe, MAX_LIMIT);
    }
}
