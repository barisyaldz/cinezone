package com.justwatch.api.controller;

import com.justwatch.api.model.VideoProgress;
import com.justwatch.api.model.VideoRating;
import com.justwatch.api.repository.VideoLikeRepository;
import com.justwatch.api.repository.VideoProgressRepository;
import com.justwatch.api.repository.VideoRatingRepository;
import com.justwatch.api.repository.WatchlistRepository;
import com.justwatch.api.security.CurrentUserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

@RestController
@RequestMapping("/api/me/videos")
public class MeVideoStateController {

    private final CurrentUserService currentUserService;
    private final VideoLikeRepository videoLikeRepository;
    private final WatchlistRepository watchlistRepository;
    private final VideoRatingRepository videoRatingRepository;
    private final VideoProgressRepository videoProgressRepository;

    public MeVideoStateController(
            CurrentUserService currentUserService,
            VideoLikeRepository videoLikeRepository,
            WatchlistRepository watchlistRepository,
            VideoRatingRepository videoRatingRepository,
            VideoProgressRepository videoProgressRepository
    ) {
        this.currentUserService = currentUserService;
        this.videoLikeRepository = videoLikeRepository;
        this.watchlistRepository = watchlistRepository;
        this.videoRatingRepository = videoRatingRepository;
        this.videoProgressRepository = videoProgressRepository;
    }

    /**
     * Kullanıcının belirli bir video için durumunu tek çağrıda döner.
     *
     * GET /api/me/videos/{videoId}/state
     */
    @GetMapping("/{videoId}/state")
    public ResponseEntity<VideoStateResponse> getState(@PathVariable Long videoId) {
        Long userId = currentUserService.getCurrentUserId();

        boolean liked = videoLikeRepository.existsByUserIdAndVideoId(userId, videoId);
        boolean inWatchlist = watchlistRepository.existsByUserIdAndVideoId(userId, videoId);

        Optional<VideoRating> myRatingOpt = videoRatingRepository.findByUserIdAndVideoId(userId, videoId);
        Integer myRating = myRatingOpt.map(VideoRating::getRating).orElse(null);

        Optional<VideoProgress> progressOpt = videoProgressRepository.findByUserIdAndVideoId(userId, videoId);
        Long progressSeconds = progressOpt.map(VideoProgress::getPositionSeconds).orElse(null);
        Long durationSeconds = progressOpt.map(VideoProgress::getDurationSeconds).orElse(null);

        return ResponseEntity.ok(
                new VideoStateResponse(liked, inWatchlist, myRating, progressSeconds, durationSeconds)
        );
    }

    public static class VideoStateResponse {
        private boolean liked;
        private boolean inWatchlist;
        private Integer myRating;
        private Long progressSeconds;
        private Long durationSeconds;

        public VideoStateResponse() {
        }

        public VideoStateResponse(boolean liked, boolean inWatchlist, Integer myRating, Long progressSeconds, Long durationSeconds) {
            this.liked = liked;
            this.inWatchlist = inWatchlist;
            this.myRating = myRating;
            this.progressSeconds = progressSeconds;
            this.durationSeconds = durationSeconds;
        }

        public boolean isLiked() {
            return liked;
        }

        public void setLiked(boolean liked) {
            this.liked = liked;
        }

        public boolean isInWatchlist() {
            return inWatchlist;
        }

        public void setInWatchlist(boolean inWatchlist) {
            this.inWatchlist = inWatchlist;
        }

        public Integer getMyRating() {
            return myRating;
        }

        public void setMyRating(Integer myRating) {
            this.myRating = myRating;
        }

        public Long getProgressSeconds() {
            return progressSeconds;
        }

        public void setProgressSeconds(Long progressSeconds) {
            this.progressSeconds = progressSeconds;
        }

        public Long getDurationSeconds() {
            return durationSeconds;
        }

        public void setDurationSeconds(Long durationSeconds) {
            this.durationSeconds = durationSeconds;
        }
    }
}
