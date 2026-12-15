package com.justwatch.api.controller;

import java.util.Map;
import com.justwatch.api.dto.VideoResponseDto;
import com.justwatch.api.mapper.VideoMapper;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;
import com.justwatch.api.service.AuditService;
import com.justwatch.api.service.CatalogCache;
import com.justwatch.api.service.TmdbService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/tmdb")
public class TmdbController {

    private final TmdbService tmdbService;
    private final AuditService auditService;
    private final CatalogCache catalogCache;

    public TmdbController(TmdbService tmdbService, AuditService auditService, CatalogCache catalogCache) {
        this.tmdbService = tmdbService;
        this.auditService = auditService;
        this.catalogCache = catalogCache;
    }

    @GetMapping("/search")
    public ResponseEntity<String> search(
            @RequestParam String query,
            @RequestParam(defaultValue = "1") int page
    ) {
        return ResponseEntity.ok()
                .header("Content-Type", "application/json")
                .body(tmdbService.searchMovie(query, page));
    }

    @GetMapping("/details")
    public ResponseEntity<String> details(@RequestParam Long movieId) {
        return ResponseEntity.ok()
                .header("Content-Type", "application/json")
                .body(tmdbService.getMovieDetails(movieId));
    }

    @GetMapping("/videos")
    public ResponseEntity<String> videos(@RequestParam Long movieId) {
        return ResponseEntity.ok()
                .header("Content-Type", "application/json")
                .body(tmdbService.getMovieVideos(movieId));
    }

    @GetMapping("/popular")
    public ResponseEntity<String> popular(
            @RequestParam(defaultValue = "1") int page
    ) {
        return ResponseEntity.ok()
                .header("Content-Type", "application/json")
                .body(tmdbService.getPopularMovies(page));
    }

    @GetMapping("/top-rated")
    public ResponseEntity<String> topRated(
            @RequestParam(defaultValue = "1") int page
    ) {
        return ResponseEntity.ok()
                .header("Content-Type", "application/json")
                .body(tmdbService.getTopRatedMovies(page));
    }

    @GetMapping("/discover/genre")
    public ResponseEntity<String> discoverByGenre(
            @RequestParam Long genreId,
            @RequestParam(defaultValue = "1") int page
    ) {
        return ResponseEntity.ok()
                .header("Content-Type", "application/json")
                .body(tmdbService.discoverMoviesByGenre(genreId, page));
    }

    /** Verilen TMDB filmlerinden katalogda olanlar: {tmdbId: filmId}. */
    @GetMapping("/existing")
    public ResponseEntity<Map<Long, Long>> existing(@RequestParam List<Long> ids) {
        return ResponseEntity.ok(tmdbService.findExisting(ids));
    }

    @PostMapping("/import")
    public ResponseEntity<VideoResponseDto> importMovie(@RequestParam Long movieId) {
        Video saved = tmdbService.importMovie(movieId);
        auditService.record(AuditAction.VIDEO_IMPORT, AuditTarget.video(saved), AuditService.detail("TMDB no", movieId));
        catalogCache.clear();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(VideoMapper.toResponse(saved));
    }

    private List<Video> logged(String source, List<Video> saved) {
        auditService.record(AuditAction.VIDEO_IMPORT, AuditTarget.of("VIDEO", null, saved.size() + " film"),
                AuditService.detail("Kaynak", source),
                AuditService.detail("Filmler", saved.stream().map(Video::getTitle).collect(Collectors.joining(", "))));
        catalogCache.clear();
        return saved;
    }

    @PostMapping("/import/bulk")
    public ResponseEntity<List<VideoResponseDto>> importBulk(
            @RequestParam String query,
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "1") int page
    ) {
        List<Video> savedVideos = logged("Arama: " + query, tmdbService.importMoviesByQuery(query, limit, page));

        List<VideoResponseDto> response = savedVideos.stream()
                .map(VideoMapper::toResponse)
                .collect(Collectors.toList());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/import/popular")
    public ResponseEntity<List<VideoResponseDto>> importPopular(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "1") int page
    ) {
        List<Video> savedVideos = logged("Popüler filmler", tmdbService.importPopularMovies(limit, page));

        List<VideoResponseDto> response = savedVideos.stream()
                .map(VideoMapper::toResponse)
                .collect(Collectors.toList());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/import/top-rated")
    public ResponseEntity<List<VideoResponseDto>> importTopRated(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "1") int page
    ) {
        List<Video> savedVideos = logged("En yüksek puanlılar", tmdbService.importTopRatedMovies(limit, page));

        List<VideoResponseDto> response = savedVideos.stream()
                .map(VideoMapper::toResponse)
                .collect(Collectors.toList());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/import/genre")
    public ResponseEntity<List<VideoResponseDto>> importByGenre(
            @RequestParam Long genreId,
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "1") int page
    ) {
        List<Video> savedVideos = logged("Tür no: " + genreId, tmdbService.importMoviesByGenre(genreId, limit, page));

        List<VideoResponseDto> response = savedVideos.stream()
                .map(VideoMapper::toResponse)
                .collect(Collectors.toList());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/import/popular/all")
    public ResponseEntity<List<VideoResponseDto>> importPopularAll(
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(defaultValue = "5") int pages
    ) {
        List<Video> savedVideos = logged("Popüler filmler (toplu)", tmdbService.importPopularMoviesBulk(limit, pages));

        List<VideoResponseDto> response = savedVideos.stream()
                .map(VideoMapper::toResponse)
                .collect(Collectors.toList());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/import/top-rated/all")
    public ResponseEntity<List<VideoResponseDto>> importTopRatedAll(
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(defaultValue = "5") int pages
    ) {
        List<Video> savedVideos = logged("En yüksek puanlılar (toplu)", tmdbService.importTopRatedMoviesBulk(limit, pages));

        List<VideoResponseDto> response = savedVideos.stream()
                .map(VideoMapper::toResponse)
                .collect(Collectors.toList());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/import/genre/all")
    public ResponseEntity<List<VideoResponseDto>> importGenreAll(
            @RequestParam Long genreId,
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(defaultValue = "5") int pages
    ) {
        List<Video> savedVideos = logged("Tür no: " + genreId + " (toplu)", tmdbService.importMoviesByGenreBulk(genreId, limit, pages));

        List<VideoResponseDto> response = savedVideos.stream()
                .map(VideoMapper::toResponse)
                .collect(Collectors.toList());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}