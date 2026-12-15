package com.justwatch.api.service;

import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class VideoBrowseService {

    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final VideoRepository videoRepository;

    public VideoBrowseService(VideoRepository videoRepository) {
        this.videoRepository = videoRepository;
    }

   
    public Page<Video> browse(String query, String genre, Integer page, Integer size, String sort) {
        int safePage = page == null ? DEFAULT_PAGE : Math.max(page, DEFAULT_PAGE);
        int safeSize = size == null ? DEFAULT_SIZE : Math.min(Math.max(size, 1), MAX_SIZE);

        Sort springSort = BrowseSort.from(sort).toSpringSort();
        Pageable pageable = PageRequest.of(safePage, safeSize, springSort);

        String q = normalize(query);
        String g = normalize(genre);

        boolean hasQuery = q != null;
        boolean hasGenre = g != null;

    

        if (hasQuery && hasGenre) {
            return videoRepository.findByTitleContainingIgnoreCaseAndGenreIgnoreCase(q, g, pageable);
        }

        if (hasQuery) {
            return videoRepository.findByTitleContainingIgnoreCase(q, pageable);
        }

        if (hasGenre) {
            return videoRepository.findByGenreIgnoreCase(g, pageable);
        }

        return videoRepository.findAll(pageable);
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }

        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            return null;
        }

        return trimmed;
    }

   
    private enum BrowseSort {
        NEWEST("newest", Sort.by(Sort.Direction.DESC, "createdAt")),
        RATING("rating", Sort.by(Sort.Direction.DESC, "rating")),
        TITLE("title", Sort.by(Sort.Direction.ASC, "title"));

        private final String key;
        private final Sort sort;

        BrowseSort(String key, Sort sort) {
            this.key = key;
            this.sort = sort;
        }

        public Sort toSpringSort() {
            return sort;
        }

        public static BrowseSort from(String raw) {
            if (raw == null || raw.isBlank()) {
                return NEWEST;
            }

            String s = raw.trim().toLowerCase(Locale.ROOT);
            for (BrowseSort bs : values()) {
                if (bs.key.equals(s)) {
                    return bs;
                }
            }

            throw new IllegalArgumentException("Geçersiz sıralama: " + raw + ". İzin verilenler: newest, rating, title");
        }
    }
}
