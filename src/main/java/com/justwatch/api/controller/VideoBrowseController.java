package com.justwatch.api.controller;

import com.justwatch.api.dto.VideoCardResponseDto;
import com.justwatch.api.model.Video;
import com.justwatch.api.service.VideoBrowseService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/videos")
public class VideoBrowseController {

    private static final String YOUTUBE_EMBED_PREFIX = "https://www.youtube.com/embed/";
    private static final String TMDB_IMAGE_W500 = "https://image.tmdb.org/t/p/w500";

    private final VideoBrowseService videoBrowseService;

    public VideoBrowseController(VideoBrowseService videoBrowseService) {
        this.videoBrowseService = videoBrowseService;
    }

    @GetMapping
    public ResponseEntity<Page<VideoCardResponseDto>> browse(
            @RequestParam(name = "query", required = false) String query,
            @RequestParam(name = "genre", required = false) String genre,
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            @RequestParam(name = "sort", required = false) String sort
    ) {
        Page<Video> result = videoBrowseService.browse(query, genre, page, size, sort);
        return ResponseEntity.ok(result.map(VideoBrowseController::toCardDto));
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