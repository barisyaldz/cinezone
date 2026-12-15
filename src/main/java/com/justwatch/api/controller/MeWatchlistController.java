package com.justwatch.api.controller;

import com.justwatch.api.dto.VideoCardResponseDto;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.WatchlistItem;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.WatchlistService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/me/watchlist")
public class MeWatchlistController {

    private static final String YOUTUBE_EMBED_PREFIX = "https://www.youtube.com/embed/";
    private static final String TMDB_IMAGE_W500 = "https://image.tmdb.org/t/p/w500";

    private final WatchlistService watchlistService;
    private final CurrentUserService currentUserService;
    private final VideoRepository videoRepository;

    public MeWatchlistController(
            WatchlistService watchlistService,
            CurrentUserService currentUserService,
            VideoRepository videoRepository
    ) {
        this.watchlistService = watchlistService;
        this.currentUserService = currentUserService;
        this.videoRepository = videoRepository;
    }

    @PostMapping("/{videoId}")
    public ResponseEntity<Void> add(@PathVariable Long videoId) {
        Long userId = currentUserService.getCurrentUserId();
        watchlistService.addToWatchlist(userId, videoId);
        return ResponseEntity.ok().build();
    }

    @GetMapping
    public ResponseEntity<List<VideoCardResponseDto>> list() {
        Long userId = currentUserService.getCurrentUserId();

        List<WatchlistItem> items = watchlistService.getWatchlistByUserId(userId);
        if (items == null || items.isEmpty()) {
            return ResponseEntity.ok(List.of());
        }

        List<Long> orderedIds = extractOrderedVideoIds(items);
        if (orderedIds.isEmpty()) {
            return ResponseEntity.ok(List.of());
        }

        Map<Long, Video> byId = loadVideosById(orderedIds);

        List<VideoCardResponseDto> out = new ArrayList<>();
        for (Long id : orderedIds) {
            Video v = byId.get(id);
            if (v == null) continue;

            out.add(toCardDto(v));
        }

        return ResponseEntity.ok(out);
    }

    @DeleteMapping("/{videoId}")
    public ResponseEntity<Void> remove(@PathVariable Long videoId) {
        Long userId = currentUserService.getCurrentUserId();
        watchlistService.removeFromWatchlist(userId, videoId);
        return ResponseEntity.noContent().build();
    }

    private static List<Long> extractOrderedVideoIds(List<WatchlistItem> items) {
        List<Long> ordered = new ArrayList<>();
        if (items == null) return ordered;

        Set<Long> seen = new LinkedHashSet<>();
        for (WatchlistItem it : items) {
            if (it == null || it.getVideoId() == null) continue;
            if (seen.add(it.getVideoId())) {
                ordered.add(it.getVideoId());
            }
        }
        return ordered;
    }

    private Map<Long, Video> loadVideosById(List<Long> orderedIds) {
        Map<Long, Video> byId = new LinkedHashMap<>();
        if (orderedIds == null || orderedIds.isEmpty()) return byId;

        List<Video> videos = videoRepository.findAllById(orderedIds);
        for (Video v : videos) {
            if (v != null && v.getId() != null) {
                byId.put(v.getId(), v);
            }
        }
        return byId;
    }

    private static VideoCardResponseDto toCardDto(Video v) {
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