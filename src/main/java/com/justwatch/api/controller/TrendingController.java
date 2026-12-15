package com.justwatch.api.controller;

import com.justwatch.api.dto.VideoCardResponseDto;
import com.justwatch.api.model.Video;
import com.justwatch.api.service.TrendingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api")
public class TrendingController {

    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 50;

    private static final String YOUTUBE_EMBED_PREFIX = "https://www.youtube.com/embed/";
    private static final String TMDB_IMAGE_W500 = "https://image.tmdb.org/t/p/w500";

    private final TrendingService trendingService;

    public TrendingController(TrendingService trendingService) {
        this.trendingService = trendingService;
    }

    @GetMapping("/trending")
    public ResponseEntity<List<VideoCardResponseDto>> trending(
            @RequestParam(name = "limit", required = false) Integer limit
    ) {
        int safeLimit = normalizeLimit(limit);

        List<Video> videos = trendingService.getTrending(safeLimit);
        List<VideoCardResponseDto> out = new ArrayList<>(videos.size());

        for (Video v : videos) {
            VideoCardResponseDto dto = toCardDto(v);
            if (dto != null) {
                out.add(dto);
            }
        }

        return ResponseEntity.ok(out);
    }

    private int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    private static VideoCardResponseDto toCardDto(Video v) {
        if (v == null) {
            return null;
        }

        return new VideoCardResponseDto(
                v.getId(),
                v.getTitle(),
                v.getDescription(),
                v.getGenre(),
                v.getRating(),
                v.getReleaseDate(),
                v.getYoutubeTrailerId(),
                buildPlayUrl(v.getYoutubeTrailerId()),
                buildPosterUrl(v.getPosterPath()),
                v.getCreatedAt()
        );
    }

    private static String buildPlayUrl(String youtubeId) {
        if (youtubeId == null || youtubeId.isBlank()) {
            return null;
        }
        return YOUTUBE_EMBED_PREFIX + youtubeId;
    }

    private static String buildPosterUrl(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        return TMDB_IMAGE_W500 + path;
    }
}