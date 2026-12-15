package com.justwatch.api.config;

import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.service.MediaStorage;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MediaInitializer implements ApplicationRunner {

    private static final String MATRIX_FILE = "The Matrix 1999 UBluray 1080p DUAL.mp4";
    private static final long MATRIX_TMDB_ID = 603L;

    private final VideoRepository videoRepository;
    private final MediaStorage mediaStorage;

    public MediaInitializer(VideoRepository videoRepository, MediaStorage mediaStorage) {
        this.videoRepository = videoRepository;
        this.mediaStorage = mediaStorage;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (mediaStorage.find(MATRIX_FILE).isEmpty()) return;

        List<Video> candidates = videoRepository.findByTitleContainingIgnoreCase("Matrix");
        for (Video v : candidates) {
            if (isTheMatrix(v)) {
                if (v.getLocalVideoPath() == null || v.getLocalVideoPath().isBlank()) {
                    v.setLocalVideoPath(MATRIX_FILE);
                    videoRepository.save(v);
                    System.out.println("[MediaInitializer] Assigned: " + v.getTitle() + " (" + v.getReleaseDate() + ")");
                }
            } else {
                // Yanlışlıkla set edildiyse diğer Matrix filmlerinden temizle
                if (MATRIX_FILE.equals(v.getLocalVideoPath())) {
                    v.setLocalVideoPath(null);
                    videoRepository.save(v);
                    System.out.println("[MediaInitializer] Cleared wrong assignment: " + v.getTitle());
                }
            }
        }
    }

    /** Aynı adlı veya aynı yıl çıkmış başka filmler var; kesin ölçüt TMDB numarasıdır. */
    private static boolean isTheMatrix(Video v) {
        if (v.getTmdbId() != null) {
            return v.getTmdbId() == MATRIX_TMDB_ID;
        }
        return "The Matrix".equalsIgnoreCase(v.getTitle().trim())
                && v.getReleaseDate() != null && v.getReleaseDate().getYear() == 1999;
    }
}
