package com.justwatch.api.dto;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class MeLibraryResponseDto {

    private List<VideoCardResponseDto> watchlist = new ArrayList<>();
    private List<VideoCardResponseDto> liked = new ArrayList<>();
    private List<RatedVideoDto> rated = new ArrayList<>();
    private List<ContinueWatchingItemDto> continueWatching = new ArrayList<>();
    private List<WatchHistoryItemDto> watchHistory = new ArrayList<>();

    public MeLibraryResponseDto() {
    }

    public List<VideoCardResponseDto> getWatchlist() { return watchlist; }
    public void setWatchlist(List<VideoCardResponseDto> watchlist) { this.watchlist = watchlist != null ? watchlist : new ArrayList<>(); }

    public List<VideoCardResponseDto> getLiked() { return liked; }
    public void setLiked(List<VideoCardResponseDto> liked) { this.liked = liked != null ? liked : new ArrayList<>(); }

    public List<RatedVideoDto> getRated() { return rated; }
    public void setRated(List<RatedVideoDto> rated) { this.rated = rated != null ? rated : new ArrayList<>(); }

    public List<ContinueWatchingItemDto> getContinueWatching() { return continueWatching; }
    public void setContinueWatching(List<ContinueWatchingItemDto> continueWatching) { this.continueWatching = continueWatching != null ? continueWatching : new ArrayList<>(); }

    public List<WatchHistoryItemDto> getWatchHistory() { return watchHistory; }
    public void setWatchHistory(List<WatchHistoryItemDto> watchHistory) { this.watchHistory = watchHistory != null ? watchHistory : new ArrayList<>(); }

    public static class RatedVideoDto {
        private VideoCardResponseDto video;
        private Integer myRating;

        public RatedVideoDto() {
        }

        public RatedVideoDto(VideoCardResponseDto video, Integer myRating) {
            this.video = video;
            this.myRating = myRating;
        }

        public VideoCardResponseDto getVideo() { return video; }
        public void setVideo(VideoCardResponseDto video) { this.video = video; }

        public Integer getMyRating() { return myRating; }
        public void setMyRating(Integer myRating) { this.myRating = myRating; }
    }

    public static class ContinueWatchingItemDto {
        private VideoCardResponseDto video;
        private Long positionSeconds;
        private Long durationSeconds;
        private Instant updatedAt;

        public ContinueWatchingItemDto() {
        }

        public ContinueWatchingItemDto(VideoCardResponseDto video, Long positionSeconds, Long durationSeconds, Instant updatedAt) {
            this.video = video;
            this.positionSeconds = positionSeconds;
            this.durationSeconds = durationSeconds;
            this.updatedAt = updatedAt;
        }

        public VideoCardResponseDto getVideo() { return video; }
        public void setVideo(VideoCardResponseDto video) { this.video = video; }

        public Long getPositionSeconds() { return positionSeconds; }
        public void setPositionSeconds(Long positionSeconds) { this.positionSeconds = positionSeconds; }

        public Long getDurationSeconds() { return durationSeconds; }
        public void setDurationSeconds(Long durationSeconds) { this.durationSeconds = durationSeconds; }

        public Instant getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    }
}
