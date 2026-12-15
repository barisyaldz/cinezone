package com.justwatch.api.service;

import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoLikeRepository;
import com.justwatch.api.repository.VideoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import com.justwatch.api.service.VideoSpecification;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TrendingService {

    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 50;

    private final VideoLikeRepository videoLikeRepository;
    private final VideoRepository videoRepository;

    public TrendingService(VideoLikeRepository videoLikeRepository, VideoRepository videoRepository) {
        this.videoLikeRepository = videoLikeRepository;
        this.videoRepository = videoRepository;
    }

    /**
     * Varsayılan limit ile trending listesi.
     */
    public List<Video> getTrending() {
        return getTrending(DEFAULT_LIMIT);
    }

    /**
     * Like sayısına göre trending videoları döner.
     *
     * Notlar:
     * - Limit normalize edilir (default + max cap).
     * - VideoLikeRepository sorgusu videoId'leri like count DESC sırasıyla döndürür.
     * - findAllById sıralamayı garanti etmediği için sıralama korunur.
     */
    public List<Video> getTrending(int limit) {
        int safeLimit = normalizeLimit(limit);

        Pageable pageable = PageRequest.of(0, safeLimit);
        Instant since = Instant.now().minus(7, ChronoUnit.DAYS);
        List<Long> topVideoIds = videoLikeRepository.findTopVideoIdsByLikeCountSince(since, pageable);

        if (topVideoIds == null || topVideoIds.isEmpty()) {
            topVideoIds = videoLikeRepository.findTopVideoIdsByLikeCount(pageable);
        }

        if (topVideoIds == null || topVideoIds.isEmpty()) {
            return topRatedFallback(safeLimit);
        }

        List<Video> videos = videoRepository.findAllById(topVideoIds);

        Map<Long, Video> byId = new HashMap<>();
        for (Video v : videos) {
            if (v != null && v.getId() != null) {
                byId.put(v.getId(), v);
            }
        }

        List<Video> ordered = new ArrayList<>(topVideoIds.size());
        for (Long id : topVideoIds) {
            Video v = byId.get(id);
            if (isPublishable(v)) {
                ordered.add(v);
            }
        }

        if (ordered.size() < safeLimit) {
            List<Video> fallback = topRatedFallback(safeLimit);
            for (Video v : fallback) {
                if (isPublishable(v) && ordered.stream().noneMatch(o -> o.getId().equals(v.getId()))) {
                    ordered.add(v);
                    if (ordered.size() >= safeLimit) break;
                }
            }
        }

        return ordered;
    }

    private static boolean isPublishable(Video v) {
        return v != null
                && v.getPosterPath() != null && !v.getPosterPath().isBlank()
                && v.getYoutubeTrailerId() != null && !v.getYoutubeTrailerId().isBlank();
    }

    /** @deprecated use isPublishable */
    private static boolean hasPoster(Video v) { return isPublishable(v); }

    private List<Video> topRatedFallback(int limit) {
        Page<Video> page = videoRepository.findAll(
                VideoSpecification.hasPoster(),
                PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "rating"))
        );
        return page.getContent();
    }

    private int normalizeLimit(int limit) {
        if (limit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }
}
