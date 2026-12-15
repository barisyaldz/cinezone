package com.justwatch.api.service;

import com.justwatch.api.dto.AdminStatsDto;
import com.justwatch.api.dto.DataQualityDto;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.VideoCommentRepository;
import com.justwatch.api.repository.VideoLikeRepository;
import com.justwatch.api.repository.VideoProgressRepository;
import com.justwatch.api.repository.VideoRatingRepository;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.repository.WatchHistoryRepository;
import com.justwatch.api.repository.WatchlistRepository;
import org.springframework.stereotype.Service;

@Service
public class AdminStatsService {

    private final UserRepository userRepository;
    private final VideoRepository videoRepository;
    private final VideoCommentRepository videoCommentRepository;
    private final VideoLikeRepository videoLikeRepository;
    private final VideoRatingRepository videoRatingRepository;
    private final WatchlistRepository watchlistRepository;
    private final VideoProgressRepository videoProgressRepository;
    private final WatchHistoryRepository watchHistoryRepository;

    public AdminStatsService(UserRepository userRepository,
                             VideoRepository videoRepository,
                             VideoCommentRepository videoCommentRepository,
                             VideoLikeRepository videoLikeRepository,
                             VideoRatingRepository videoRatingRepository,
                             WatchlistRepository watchlistRepository,
                             VideoProgressRepository videoProgressRepository,
                             WatchHistoryRepository watchHistoryRepository) {
        this.userRepository = userRepository;
        this.videoRepository = videoRepository;
        this.videoCommentRepository = videoCommentRepository;
        this.videoLikeRepository = videoLikeRepository;
        this.videoRatingRepository = videoRatingRepository;
        this.watchlistRepository = watchlistRepository;
        this.videoProgressRepository = videoProgressRepository;
        this.watchHistoryRepository = watchHistoryRepository;
    }

    public AdminStatsDto getStats() {
        AdminStatsDto dto = new AdminStatsDto();

        dto.setTotalUsers(userRepository.count());
        dto.setEnabledUsers(userRepository.countByEnabled(true));
        dto.setDisabledUsers(userRepository.countByEnabled(false));
        dto.setAdminUsers(userRepository.countByRole("ADMIN"));

        dto.setTotalVideos(videoRepository.count());
        dto.setTotalComments(videoCommentRepository.count());
        dto.setTotalLikes(videoLikeRepository.count());
        dto.setTotalRatings(videoRatingRepository.count());
        dto.setTotalWatchlistItems(watchlistRepository.count());
        dto.setTotalProgressRecords(videoProgressRepository.count());
        dto.setTotalWatchHistoryRecords(watchHistoryRepository.count());

        return dto;
    }

    public DataQualityDto getDataQuality() {
        long total             = videoRepository.count();
        long fullyComplete     = videoRepository.countFullyComplete();
        long missingPoster     = videoRepository.countMissingPoster();
        long missingBackdrop   = videoRepository.countMissingBackdrop();
        long missingGenre      = videoRepository.countMissingGenre();
        long missingRating     = videoRepository.countMissingRating();
        long missingTrailer    = videoRepository.countMissingTrailer();
        long missingDescription = videoRepository.countMissingDescription();
        long missingReleaseDate = videoRepository.countMissingReleaseDate();

        return DataQualityDto.of(total, fullyComplete, missingPoster, missingBackdrop,
                missingGenre, missingRating, missingTrailer, missingDescription, missingReleaseDate);
    }
}
