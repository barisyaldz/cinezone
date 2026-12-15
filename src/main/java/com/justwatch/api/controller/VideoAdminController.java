package com.justwatch.api.controller;

import com.justwatch.api.service.CatalogCache;
import com.justwatch.api.service.GenreService;
import com.justwatch.api.dto.VideoCardResponseDto;
import com.justwatch.api.dto.VideoRequestDto;
import com.justwatch.api.dto.VideoResponseDto;
import com.justwatch.api.mapper.VideoMapper;
import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.service.VideoService;
import com.justwatch.api.service.VideoSpecification;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;

@RestController
@RequestMapping("/api/admin/videos")
public class VideoAdminController {

    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final VideoService videoService;
    private final VideoRepository videoRepository;
    private final GenreService genreService;
    private final CatalogCache catalogCache;

    public VideoAdminController(VideoService videoService, VideoRepository videoRepository,
                                GenreService genreService, CatalogCache catalogCache) {
        this.videoService = videoService;
        this.videoRepository = videoRepository;
        this.genreService = genreService;
        this.catalogCache = catalogCache;
    }

    @GetMapping
    public ResponseEntity<Page<VideoCardResponseDto>> list(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestParam(name = "query", required = false) String query,
            @RequestParam(name = "genre", required = false) String genre,
            @RequestParam(name = "sort", defaultValue = "newest") String sort,
            @RequestParam(name = "minRating", required = false) Double minRating,
            @RequestParam(name = "maxRating", required = false) Double maxRating,
            @RequestParam(name = "fromYear", required = false) Integer fromYear,
            @RequestParam(name = "toYear", required = false) Integer toYear
    ) {
        int safePage = Math.max(page, DEFAULT_PAGE);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);

        Sort springSort = resolveSort(sort);
        PageRequest pageable = PageRequest.of(safePage, safeSize, springSort);

        Specification<Video> spec = VideoSpecification.build(query, genre, minRating, maxRating, null, fromYear, toYear);
        Page<Video> videoPage = videoRepository.findAll(spec, pageable);
        return ResponseEntity.ok(videoPage.map(VideoMapper::toCard));
    }

    @GetMapping("/{videoId}")
    public ResponseEntity<VideoResponseDto> getOne(@PathVariable Long videoId) {
        Video video = videoService.getVideoById(videoId);
        return ResponseEntity.ok(VideoMapper.toResponse(video));
    }

    @PostMapping
    public ResponseEntity<VideoResponseDto> create(@Valid @RequestBody VideoRequestDto request) {
        Video entity = VideoMapper.toEntity(request);
        Video saved = videoService.addVideo(entity);
        catalogCache.clear();
        return ResponseEntity.status(HttpStatus.CREATED).body(VideoMapper.toResponse(saved));
    }

    @PutMapping("/{videoId}")
    public ResponseEntity<VideoResponseDto> update(
            @PathVariable Long videoId,
            @Valid @RequestBody VideoRequestDto request
    ) {
        Video patch = new Video();
        VideoMapper.updateEntity(patch, request);
        Video saved = videoService.updateVideo(videoId, patch);
        catalogCache.clear();
        return ResponseEntity.ok(VideoMapper.toResponse(saved));
    }

    @DeleteMapping("/{videoId}")
    public ResponseEntity<Void> delete(@PathVariable Long videoId) {
        videoService.deleteVideo(videoId);
        catalogCache.clear();
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/genres/replace")
    public ResponseEntity<Integer> replaceGenre(@RequestBody GenreReplaceRequest req) {
        int updated = genreService.replace(req.getOldGenre(), req.getNewGenre());
        catalogCache.clear();
        return ResponseEntity.ok(updated);
    }

    private Sort resolveSort(String raw) {
        if (raw == null) return Sort.by(Sort.Direction.DESC, "releaseDate");
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "oldest"   -> Sort.by(Sort.Direction.ASC, "releaseDate");
            case "rating"   -> Sort.by(Sort.Direction.DESC, "rating");
            case "title"    -> Sort.by(Sort.Direction.ASC, "title");
            case "shortest" -> Sort.by(Sort.Direction.ASC, "durationMinutes");
            case "longest"  -> Sort.by(Sort.Direction.DESC, "durationMinutes");
            case "added"    -> Sort.by(Sort.Direction.DESC, "createdAt");
            default         -> Sort.by(Sort.Direction.DESC, "releaseDate");
        };
    }

    public static class GenreReplaceRequest {
        private String oldGenre;
        private String newGenre;

        public String getOldGenre() { return oldGenre; }
        public void setOldGenre(String oldGenre) { this.oldGenre = oldGenre; }

        public String getNewGenre() { return newGenre; }
        public void setNewGenre(String newGenre) { this.newGenre = newGenre; }
    }
}
