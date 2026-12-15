package com.justwatch.api.service;

import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.dto.VideoDetailResponseDto;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.VideoProgress;
import com.justwatch.api.model.VideoRating;
import com.justwatch.api.repository.*;
import com.justwatch.api.security.CurrentUserService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class VideoDetailService {

    private static final int DEFAULT_SIMILAR_LIMIT = 10;

    private static final String YOUTUBE_EMBED_PREFIX = "https://www.youtube.com/embed/";
    private static final String TMDB_IMAGE_W500 = "https://image.tmdb.org/t/p/w500";
    private static final String TMDB_IMAGE_BACKDROP = "https://image.tmdb.org/t/p/w1280";

    private final CurrentUserService currentUserService;

    private final VideoRepository videoRepository;
    private final VideoLikeRepository videoLikeRepository;
    private final WatchlistRepository watchlistRepository;
    private final VideoRatingRepository videoRatingRepository;
    private final VideoProgressRepository videoProgressRepository;
    private final VideoCommentRepository videoCommentRepository;

    private final VideoRecommendationService videoRecommendationService;

    public VideoDetailService(
            CurrentUserService currentUserService,
            VideoRepository videoRepository,
            VideoLikeRepository videoLikeRepository,
            WatchlistRepository watchlistRepository,
            VideoRatingRepository videoRatingRepository,
            VideoProgressRepository videoProgressRepository,
            VideoCommentRepository videoCommentRepository,
            VideoRecommendationService videoRecommendationService
    ) {
        this.currentUserService = currentUserService;
        this.videoRepository = videoRepository;
        this.videoLikeRepository = videoLikeRepository;
        this.watchlistRepository = watchlistRepository;
        this.videoRatingRepository = videoRatingRepository;
        this.videoProgressRepository = videoProgressRepository;
        this.videoCommentRepository = videoCommentRepository;
        this.videoRecommendationService = videoRecommendationService;
    }

    public VideoDetailResponseDto getDetail(Long videoId) {
        if (videoId == null) {
            throw new RuntimeException("Film bilgisi eksik.");
        }

        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new NotFoundException("Film bulunamadı."));

        VideoDetailResponseDto.VideoDto videoDto = toVideoDto(video);
        VideoDetailResponseDto.StatsDto statsDto = buildStats(videoId);

        Optional<Long> userIdOpt = tryResolveCurrentUserId();
        VideoDetailResponseDto.MyStateDto myStateDto = userIdOpt
                .map(userId -> buildMyState(userId, videoId))
                .orElse(null);

        List<VideoDetailResponseDto.VideoCardDto> similarDtos = buildSimilar(videoId);

        return new VideoDetailResponseDto(videoDto, statsDto, myStateDto, similarDtos);
    }

    private Optional<Long> tryResolveCurrentUserId() {
        try {
            return Optional.ofNullable(currentUserService.getCurrentUserId());
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    private VideoDetailResponseDto.StatsDto buildStats(Long videoId) {
        long likeCount = videoLikeRepository.countByVideoId(videoId);

        long ratingCount = videoRatingRepository.countByVideoId(videoId);
        Double avgRating = videoRatingRepository.findAverageRatingByVideoId(videoId).orElse(null);

        // Sayım için yorum satırı çekmeye gerek yok: doğrudan COUNT.
        long commentCount = videoCommentRepository.countByVideoId(videoId);

        return new VideoDetailResponseDto.StatsDto(likeCount, avgRating, ratingCount, commentCount);
    }

    private VideoDetailResponseDto.MyStateDto buildMyState(Long userId, Long videoId) {
        boolean liked = videoLikeRepository.existsByUserIdAndVideoId(userId, videoId);
        boolean inWatchlist = watchlistRepository.existsByUserIdAndVideoId(userId, videoId);

        Optional<VideoRating> ratingOpt = videoRatingRepository.findByUserIdAndVideoId(userId, videoId);
        Integer myRating = ratingOpt.map(VideoRating::getRating).orElse(null);

        Optional<VideoProgress> progressOpt = videoProgressRepository.findByUserIdAndVideoId(userId, videoId);
        VideoDetailResponseDto.ProgressDto progressDto = progressOpt
                .map(p -> new VideoDetailResponseDto.ProgressDto(
                        p.getPositionSeconds(),
                        p.getDurationSeconds(),
                        p.getUpdatedAt()
                ))
                .orElse(null);

        return new VideoDetailResponseDto.MyStateDto(liked, inWatchlist, myRating, progressDto);
    }

    private List<VideoDetailResponseDto.VideoCardDto> buildSimilar(Long videoId) {
        List<Video> similar = videoRecommendationService.recommendSimilar(videoId, DEFAULT_SIMILAR_LIMIT);

        List<VideoDetailResponseDto.VideoCardDto> out = new ArrayList<>();
        for (Video v : similar) {
            if (v != null) {
                out.add(toVideoCardDto(v));
            }
        }

        return out;
    }

    private VideoDetailResponseDto.VideoDto toVideoDto(Video v) {
        VideoDetailResponseDto.VideoDto dto = new VideoDetailResponseDto.VideoDto(
                v.getId(),
                v.getTmdbId(),
                v.getTitle(),
                v.getDescription(),
                v.getGenre(),
                v.getRating(),
                v.getReleaseDate(),
                v.getYoutubeTrailerId(),
                buildPlayUrl(v.getYoutubeTrailerId()),
                buildPosterUrl(v.getPosterPath()),
                buildBackdropUrl(v.getBackdropPath()),
                v.getCreatedAt()
        );
        dto.setLocalVideoUrl(com.justwatch.api.mapper.VideoMapper.buildLocalVideoUrl(v.getLocalVideoPath()));
        dto.setDurationMinutes(v.getDurationMinutes());
        return dto;
    }

    private VideoDetailResponseDto.VideoCardDto toVideoCardDto(Video v) {
        return new VideoDetailResponseDto.VideoCardDto(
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

    private String buildPlayUrl(String youtubeId) {
        if (youtubeId == null || youtubeId.isBlank()) {
            return null;
        }
        return YOUTUBE_EMBED_PREFIX + youtubeId;
    }

    private String buildPosterUrl(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        return TMDB_IMAGE_W500 + path;
    }

    private String buildBackdropUrl(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        return TMDB_IMAGE_BACKDROP + path;
    }
}