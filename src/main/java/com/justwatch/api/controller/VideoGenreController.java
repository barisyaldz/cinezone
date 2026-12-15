package com.justwatch.api.controller;

import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.service.CatalogCache;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;


@RestController
@RequestMapping("/api")
public class VideoGenreController {

    private final VideoRepository videoRepository;
    private final CatalogCache catalogCache;

    public VideoGenreController(VideoRepository videoRepository, CatalogCache catalogCache) {
        this.videoRepository = videoRepository;
        this.catalogCache = catalogCache;
    }

    @GetMapping("/genres")
    public ResponseEntity<List<String>> listGenres() {
        return ResponseEntity.ok(catalogCache.genres(this::loadGenres));
    }

    private List<String> loadGenres() {
        List<String> raw = videoRepository.findAllDistinctGenres();
        TreeSet<String> unique = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String genre : raw) {
            if (genre == null || genre.isBlank()) continue;
            Arrays.stream(genre.split(","))
                  .map(String::trim)
                  .filter(g -> !g.isEmpty())
                  .forEach(unique::add);
        }
        return List.copyOf(unique);
    }
}