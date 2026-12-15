package com.justwatch.api.service;

import com.justwatch.api.dto.UserStatsDto;
import com.justwatch.api.repository.VideoProgressRepository;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.repository.VideoWatchTimeRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class UserStatsService {

    private final VideoProgressRepository videoProgressRepository;
    private final VideoWatchTimeRepository videoWatchTimeRepository;
    private final VideoRepository videoRepository;

    public UserStatsService(VideoProgressRepository videoProgressRepository,
                            VideoWatchTimeRepository videoWatchTimeRepository,
                            VideoRepository videoRepository) {
        this.videoProgressRepository = videoProgressRepository;
        this.videoWatchTimeRepository = videoWatchTimeRepository;
        this.videoRepository = videoRepository;
    }

    /**
     * Üç sorgu, hepsi sabit: gerçek toplam izleme süresi (SUM), izlenmiş sayılan film
     * sayısı (COUNT) ve izlenen videoların tür kolonu.
     *
     * Süre ve film sayısı konumdan değil gerçek oynatma süresinden (VideoWatchTime)
     * gelir: ileri sarma süre kazandırmaz, açıp kapatılan film izlenmiş sayılmaz.
     */
    public UserStatsDto getStats(Long userId) {
        long totalSeconds = videoWatchTimeRepository.sumWatchedSeconds(userId);
        long watchCount = videoWatchTimeRepository.countWatchedFilms(userId);

        UserStatsDto dto = new UserStatsDto();
        dto.setTotalWatchTimeMinutes(totalSeconds / 60);
        dto.setTotalFilmsWatched(watchCount);
        dto.setFavoriteGenre(findFavoriteGenre(userId));
        return dto;
    }

    private String findFavoriteGenre(Long userId) {
        List<Long> videoIds = videoProgressRepository.findDistinctVideoIdsByUserId(userId);
        if (videoIds.isEmpty()) return null;

        Map<String, Long> genreCount = new HashMap<>();
        for (String genre : videoRepository.findGenresByIdIn(videoIds)) {
            if (genre == null) continue;
            for (String g : genre.split(",")) {
                String trimmed = g.trim();
                if (!trimmed.isEmpty()) genreCount.merge(trimmed, 1L, Long::sum);
            }
        }

        return genreCount.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
    }
}
