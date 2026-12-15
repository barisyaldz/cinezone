package com.justwatch.api.controller;

import com.justwatch.api.dto.VideoCardResponseDto;
import com.justwatch.api.dto.VideoSuggestionDto;
import com.justwatch.api.mapper.VideoMapper;
import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.service.CatalogCache;
import com.justwatch.api.service.VideoSpecification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/videos")
public class VideoDiscoveryController {

    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final VideoRepository videoRepository;
    private final CatalogCache catalogCache;

    public VideoDiscoveryController(VideoRepository videoRepository, CatalogCache catalogCache) {
        this.videoRepository = videoRepository;
        this.catalogCache = catalogCache;
    }

    @GetMapping("/search/suggestions")
    public ResponseEntity<List<VideoSuggestionDto>> searchSuggestions(@RequestParam(name = "q") String q) {
        if (q == null || q.isBlank() || q.trim().length() < 2) return ResponseEntity.ok(List.of());
        PageRequest pageable = PageRequest.of(0, 8);
        return ResponseEntity.ok(videoRepository.findSuggestions(q.trim(), pageable));
    }

    @GetMapping("/search")
    public ResponseEntity<Page<VideoCardResponseDto>> search(
            @RequestParam(name = "query") String query,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestParam(name = "sort", defaultValue = "newest") String sort
    ) {
        if (query == null || query.isBlank()) throw new RuntimeException("Arama metni boş olamaz.");
        int safePage = Math.max(page, DEFAULT_PAGE);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        Sort springSort = resolveSearchSort(sort);
        PageRequest pageable = PageRequest.of(safePage, safeSize, springSort);
        Specification<Video> spec = VideoSpecification.build(query.trim(), null, null, null, null, null, null);
        return ResponseEntity.ok(videoRepository.findAll(spec, pageable).map(VideoMapper::toCard));
    }

    @GetMapping("/discover")
    public ResponseEntity<Page<VideoCardResponseDto>> discover(
            @RequestParam(name = "query", required = false) String query,
            @RequestParam(name = "genre", required = false) String genre,
            @RequestParam(name = "minRating", required = false) Double minRating,
            @RequestParam(name = "maxRating", required = false) Double maxRating,
            @RequestParam(name = "year", required = false) Integer year,
            @RequestParam(name = "fromYear", required = false) Integer fromYear,
            @RequestParam(name = "toYear", required = false) Integer toYear,
            @RequestParam(name = "minDuration", required = false) Integer minDuration,
            @RequestParam(name = "maxDuration", required = false) Integer maxDuration,
            @RequestParam(name = "sort", defaultValue = "newest") String sort,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {
        int safePage = Math.max(page, DEFAULT_PAGE);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        Sort springSort = resolveDiscoverSort(sort);
        PageRequest pageable = PageRequest.of(safePage, safeSize, springSort);
        Specification<Video> spec = VideoSpecification.build(query, genre, minRating, maxRating, year, fromYear, toYear, minDuration, maxDuration);
        // Serbest metin önbelleğe girmez: her arama farklı, önbelleği boşuna doldururdu.
        if (query != null && !query.isBlank()) {
            return ResponseEntity.ok(videoRepository.findAll(spec, pageable).map(VideoMapper::toCard));
        }
        return cached(java.util.Arrays.asList("discover", genre, minRating, maxRating, year, fromYear, toYear,
                minDuration, maxDuration, springSort, safePage, safeSize), spec, pageable);
    }

    @GetMapping("/top-rated")
    public ResponseEntity<Page<VideoCardResponseDto>> topRated(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {
        int safePage = Math.max(page, DEFAULT_PAGE);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "rating"));
        return cached(List.of("top-rated", safePage, safeSize), VideoSpecification.hasPoster(), pageable);
    }

    @GetMapping("/new-releases")
    public ResponseEntity<Page<VideoCardResponseDto>> newReleases(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {
        int safePage = Math.max(page, DEFAULT_PAGE);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "releaseDate"));
        return cached(List.of("new-releases", safePage, safeSize), VideoSpecification.hasPoster(), pageable);
    }

    @GetMapping("/by-genre/{genre}")
    public ResponseEntity<Page<VideoCardResponseDto>> byGenre(
            @PathVariable String genre,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestParam(name = "sort", defaultValue = "rating") String sort
    ) {
        int safePage = Math.max(page, DEFAULT_PAGE);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        Sort springSort = resolveGenreSort(sort);
        PageRequest pageable = PageRequest.of(safePage, safeSize, springSort);
        Specification<Video> spec = VideoSpecification.build(null, genre, null, null, null, null, null);
        return cached(List.of("by-genre", genre, springSort, safePage, safeSize), spec, pageable);
    }

    private ResponseEntity<Page<VideoCardResponseDto>> cached(List<Object> key, Specification<Video> spec, PageRequest pageable) {
        return ResponseEntity.ok(catalogCache.get(key, () -> videoRepository.findAll(spec, pageable).map(VideoMapper::toCard)));
    }

    private Sort resolveSearchSort(String raw) {
        if (raw == null) return Sort.by(Sort.Direction.DESC, "releaseDate");
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "rating"   -> Sort.by(Sort.Direction.DESC, "rating");
            case "title"    -> Sort.by(Sort.Direction.ASC, "title");
            case "oldest"   -> Sort.by(Sort.Direction.ASC, "releaseDate");
            case "shortest" -> Sort.by(Sort.Direction.ASC, "durationMinutes");
            case "longest"  -> Sort.by(Sort.Direction.DESC, "durationMinutes");
            default         -> Sort.by(Sort.Direction.DESC, "releaseDate"); // newest
        };
    }

    private Sort resolveDiscoverSort(String raw) {
        if (raw == null) return Sort.by(Sort.Direction.DESC, "releaseDate");
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "oldest"   -> Sort.by(Sort.Direction.ASC, "releaseDate");
            case "rating"   -> Sort.by(Sort.Direction.DESC, "rating");
            case "title"    -> Sort.by(Sort.Direction.ASC, "title");
            case "shortest" -> Sort.by(Sort.Direction.ASC, "durationMinutes");
            case "longest"  -> Sort.by(Sort.Direction.DESC, "durationMinutes");
            default         -> Sort.by(Sort.Direction.DESC, "releaseDate"); // newest
        };
    }

    private Sort resolveGenreSort(String raw) {
        if (raw == null) return Sort.by(Sort.Direction.DESC, "rating");
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "newest"   -> Sort.by(Sort.Direction.DESC, "releaseDate");
            case "oldest"   -> Sort.by(Sort.Direction.ASC, "releaseDate");
            case "title"    -> Sort.by(Sort.Direction.ASC, "title");
            case "shortest" -> Sort.by(Sort.Direction.ASC, "durationMinutes");
            case "longest"  -> Sort.by(Sort.Direction.DESC, "durationMinutes");
            default         -> Sort.by(Sort.Direction.DESC, "rating");
        };
    }
}
