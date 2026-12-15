package com.justwatch.api.service;

import com.justwatch.api.dto.HomeRowsResponseDto;
import com.justwatch.api.dto.VideoCardResponseDto;
import com.justwatch.api.mapper.VideoMapper;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.VideoProgress;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.security.CurrentUserService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class HomeRowsService {

    private static final int ROW_LIMIT = 20;

    private final VideoRepository videoRepository;
    private final TrendingService trendingService;
    private final VideoRecommendationService videoRecommendationService;
    private final VideoProgressService videoProgressService;
    private final CurrentUserService currentUserService;
    private final CatalogCache catalogCache;

    public HomeRowsService(VideoRepository videoRepository,
                           TrendingService trendingService,
                           VideoRecommendationService videoRecommendationService,
                           VideoProgressService videoProgressService,
                           CurrentUserService currentUserService,
                           CatalogCache catalogCache) {
        this.videoRepository = videoRepository;
        this.trendingService = trendingService;
        this.videoRecommendationService = videoRecommendationService;
        this.videoProgressService = videoProgressService;
        this.currentUserService = currentUserService;
        this.catalogCache = catalogCache;
    }

    public HomeRowsResponseDto getRows() {
        // Herkese aynı görünen satırlar önbellekten; kişisel satırlar her istekte eklenir.
        HomeRowsResponseDto shared = catalogCache.get(List.of("home"), this::buildSharedRows);
        List<HomeRowsResponseDto.HomeRowDto> rows = new ArrayList<>(shared.getRows());
        addPersonalRows(rows);
        return new HomeRowsResponseDto(shared.getHero(), rows);
    }

    private HomeRowsResponseDto buildSharedRows() {
        List<Video> trending = safe(trendingService.getTrending(ROW_LIMIT));
        List<Video> topRated = videoRepository.findAll(
                VideoSpecification.hasPoster(),
                PageRequest.of(0, ROW_LIMIT, Sort.by(Sort.Direction.DESC, "rating"))).getContent();
        List<Video> newReleases = videoRepository.findAll(
                VideoSpecification.hasPoster(),
                PageRequest.of(0, ROW_LIMIT, Sort.by(Sort.Direction.DESC, "releaseDate"))).getContent();

        List<Video> action = videoRepository.findAll(
                VideoSpecification.build(null, "Action", null, null, null, null, null),
                PageRequest.of(0, ROW_LIMIT, Sort.by(Sort.Direction.DESC, "rating"))).getContent();
        List<Video> drama = videoRepository.findAll(
                VideoSpecification.build(null, "Drama", null, null, null, null, null),
                PageRequest.of(0, ROW_LIMIT, Sort.by(Sort.Direction.DESC, "rating"))).getContent();
        List<Video> comedy = videoRepository.findAll(
                VideoSpecification.build(null, "Comedy", null, null, null, null, null),
                PageRequest.of(0, ROW_LIMIT, Sort.by(Sort.Direction.DESC, "rating"))).getContent();

        List<HomeRowsResponseDto.HomeRowDto> rows = new ArrayList<>();
        rows.add(row("Şu Anda Popüler", "TRENDING", null, toCards(trending)));
        rows.add(row("En Çok Puan Alanlar", "TOP_RATED", null, toCards(topRated)));
        rows.add(row("Yeni Çıkanlar", "NEW_RELEASES", null, toCards(newReleases)));
        rows.add(row("Aksiyon Filmleri", "GENRE", "Action", toCards(action)));
        rows.add(row("Dram Filmleri", "GENRE", "Drama", toCards(drama)));
        rows.add(row("Komedi Filmleri", "GENRE", "Comedy", toCards(comedy)));

        return new HomeRowsResponseDto(buildHero(trending, topRated, newReleases), rows);
    }

    private void addPersonalRows(List<HomeRowsResponseDto.HomeRowDto> rows) {
        Long userId = tryGetUserId();
        if (userId != null) {
            List<VideoProgress> progressList = safe(videoProgressService.getContinueWatching(userId, ROW_LIMIT));
            if (!progressList.isEmpty()) {
                List<Long> progressVideoIds = progressList.stream()
                        .filter(p -> p != null && p.getVideoId() != null)
                        .map(VideoProgress::getVideoId)
                        .collect(Collectors.toList());

                // findAllById sırayı korumaz: en son izlenen film başta kalmalı.
                Map<Long, Video> byId = videoRepository.findAllById(progressVideoIds).stream()
                        .collect(Collectors.toMap(Video::getId, v -> v));
                List<Video> progressVideos = progressVideoIds.stream().map(byId::get).filter(Objects::nonNull).toList();
                rows.add(row("İzlemeye Devam Et", "CONTINUE_WATCHING", null, toCards(progressVideos)));
            }

            Long seedVideoId = progressList.isEmpty() ? null : progressList.get(0).getVideoId();
            List<Video> recommended;
            if (seedVideoId != null) {
                recommended = safe(videoRecommendationService.recommendSimilar(seedVideoId, ROW_LIMIT));
            } else {
                recommended = safe(videoRecommendationService.getRecommendationsForUser(userId, ROW_LIMIT));
            }
            if (!recommended.isEmpty()) {
                rows.add(row("Sana Özel Öneriler", "RECOMMENDED", null, toCards(recommended)));
            }
        }
    }

    private VideoCardResponseDto buildHero(List<Video> trending, List<Video> topRated, List<Video> newReleases) {
        if (!trending.isEmpty()) return VideoMapper.toCard(trending.get(0));
        if (!topRated.isEmpty()) return VideoMapper.toCard(topRated.get(0));
        if (!newReleases.isEmpty()) return VideoMapper.toCard(newReleases.get(0));
        return null;
    }

    private Long tryGetUserId() {
        try {
            return currentUserService.getCurrentUserId();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private List<VideoCardResponseDto> toCards(List<Video> videos) {
        List<VideoCardResponseDto> out = new ArrayList<>();
        for (Video v : videos) {
            if (isPublishable(v)) out.add(VideoMapper.toCard(v));
        }
        return out;
    }

    private static boolean isPublishable(Video v) {
        return v != null
                && v.getPosterPath() != null && !v.getPosterPath().isBlank()
                && v.getYoutubeTrailerId() != null && !v.getYoutubeTrailerId().isBlank();
    }

    private HomeRowsResponseDto.HomeRowDto row(String title, String type, String genre, List<VideoCardResponseDto> items) {
        return new HomeRowsResponseDto.HomeRowDto(title, type, genre, items);
    }

    private static <T> List<T> safe(List<T> list) {
        return list != null ? list : List.of();
    }
}
