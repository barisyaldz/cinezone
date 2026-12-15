package com.justwatch.api.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class VideoDetailResponseDto {

    private VideoDto video;
    private StatsDto stats;
    private MyStateDto myState;
    private List<VideoCardDto> similar = new ArrayList<>();

    public VideoDetailResponseDto() {
    }

    public VideoDetailResponseDto(VideoDto video, StatsDto stats, MyStateDto myState, List<VideoCardDto> similar) {
        this.video = video;
        this.stats = stats;
        this.myState = myState;
        this.similar = similar != null ? similar : new ArrayList<>();
    }

    public VideoDto getVideo() {
        return video;
    }

    public void setVideo(VideoDto video) {
        this.video = video;
    }

    public StatsDto getStats() {
        return stats;
    }

    public void setStats(StatsDto stats) {
        this.stats = stats;
    }

    public MyStateDto getMyState() {
        return myState;
    }

    public void setMyState(MyStateDto myState) {
        this.myState = myState;
    }

    public List<VideoCardDto> getSimilar() {
        return similar;
    }

    public void setSimilar(List<VideoCardDto> similar) {
        this.similar = similar != null ? similar : new ArrayList<>();
    }

    // ===== VIDEO (DETAIL) =====
    public static class VideoDto {
        private Long id;
        private Long tmdbId;

        private String title;
        private String description;
        private String genre;
        private Double rating;
        private LocalDate releaseDate;

        private String youtubeTrailerId;
        private String playUrl;

        private String posterUrl;
        private String backdropUrl;
        private String localVideoUrl;
        private Integer durationMinutes;

        private Instant createdAt;

        public String getLocalVideoUrl() { return localVideoUrl; }
        public void setLocalVideoUrl(String localVideoUrl) { this.localVideoUrl = localVideoUrl; }

        public Integer getDurationMinutes() { return durationMinutes; }
        public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }

        public VideoDto() {
        }

        public VideoDto(Long id,
                        Long tmdbId,
                        String title,
                        String description,
                        String genre,
                        Double rating,
                        LocalDate releaseDate,
                        String youtubeTrailerId,
                        String playUrl,
                        String posterUrl,
                        String backdropUrl,
                        Instant createdAt) {
            this.id = id;
            this.tmdbId = tmdbId;
            this.title = title;
            this.description = description;
            this.genre = genre;
            this.rating = rating;
            this.releaseDate = releaseDate;
            this.youtubeTrailerId = youtubeTrailerId;
            this.playUrl = playUrl;
            this.posterUrl = posterUrl;
            this.backdropUrl = backdropUrl;
            this.createdAt = createdAt;
        }

        public Long getId() {
            return id;
        }

        public Long getTmdbId() {
            return tmdbId;
        }

        public void setTmdbId(Long tmdbId) {
            this.tmdbId = tmdbId;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getGenre() {
            return genre;
        }

        public void setGenre(String genre) {
            this.genre = genre;
        }

        public Double getRating() {
            return rating;
        }

        public void setRating(Double rating) {
            this.rating = rating;
        }

        public LocalDate getReleaseDate() {
            return releaseDate;
        }

        public void setReleaseDate(LocalDate releaseDate) {
            this.releaseDate = releaseDate;
        }

        public String getYoutubeTrailerId() {
            return youtubeTrailerId;
        }

        public void setYoutubeTrailerId(String youtubeTrailerId) {
            this.youtubeTrailerId = youtubeTrailerId;
        }

        public String getPlayUrl() {
            return playUrl;
        }

        public void setPlayUrl(String playUrl) {
            this.playUrl = playUrl;
        }

        public String getPosterUrl() {
            return posterUrl;
        }

        public void setPosterUrl(String posterUrl) {
            this.posterUrl = posterUrl;
        }

        public String getBackdropUrl() {
            return backdropUrl;
        }

        public void setBackdropUrl(String backdropUrl) {
            this.backdropUrl = backdropUrl;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(Instant createdAt) {
            this.createdAt = createdAt;
        }
    }

    // ===== STATS =====
    public static class StatsDto {
        private long likeCount;
        private Double avgRating;
        private long ratingCount;
        private long commentCount;

        public StatsDto() {
        }

        public StatsDto(long likeCount, Double avgRating, long ratingCount, long commentCount) {
            this.likeCount = likeCount;
            this.avgRating = avgRating;
            this.ratingCount = ratingCount;
            this.commentCount = commentCount;
        }

        public long getLikeCount() {
            return likeCount;
        }

        public void setLikeCount(long likeCount) {
            this.likeCount = likeCount;
        }

        public Double getAvgRating() {
            return avgRating;
        }

        public void setAvgRating(Double avgRating) {
            this.avgRating = avgRating;
        }

        public long getRatingCount() {
            return ratingCount;
        }

        public void setRatingCount(long ratingCount) {
            this.ratingCount = ratingCount;
        }

        public long getCommentCount() {
            return commentCount;
        }

        public void setCommentCount(long commentCount) {
            this.commentCount = commentCount;
        }
    }

    // ===== USER STATE =====
    public static class MyStateDto {
        private boolean liked;
        private boolean inWatchlist;
        private Integer myRating;
        private ProgressDto progress;

        public MyStateDto() {
        }

        public MyStateDto(boolean liked, boolean inWatchlist, Integer myRating, ProgressDto progress) {
            this.liked = liked;
            this.inWatchlist = inWatchlist;
            this.myRating = myRating;
            this.progress = progress;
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

        public ProgressDto getProgress() {
            return progress;
        }

        public void setProgress(ProgressDto progress) {
            this.progress = progress;
        }
    }

    public static class ProgressDto {
        private Long positionSeconds;
        private Long durationSeconds;
        private Instant updatedAt;

        public ProgressDto() {
        }

        public ProgressDto(Long positionSeconds, Long durationSeconds, Instant updatedAt) {
            this.positionSeconds = positionSeconds;
            this.durationSeconds = durationSeconds;
            this.updatedAt = updatedAt;
        }

        public Long getPositionSeconds() {
            return positionSeconds;
        }

        public void setPositionSeconds(Long positionSeconds) {
            this.positionSeconds = positionSeconds;
        }

        public Long getDurationSeconds() {
            return durationSeconds;
        }

        public void setDurationSeconds(Long durationSeconds) {
            this.durationSeconds = durationSeconds;
        }

        public Instant getUpdatedAt() {
            return updatedAt;
        }

        public void setUpdatedAt(Instant updatedAt) {
            this.updatedAt = updatedAt;
        }
    }

    // ===== SIMILAR CARD =====
    public static class VideoCardDto {
        private Long id;
        private String title;
        private String description;
        private String genre;
        private Double rating;
        private LocalDate releaseDate;

        private String youtubeTrailerId;
        private String playUrl;

        private String posterUrl;

        private Instant createdAt;

        public VideoCardDto() {
        }

        public VideoCardDto(Long id,
                            String title,
                            String description,
                            String genre,
                            Double rating,
                            LocalDate releaseDate,
                            String youtubeTrailerId,
                            String playUrl,
                            String posterUrl,
                            Instant createdAt) {
            this.id = id;
            this.title = title;
            this.description = description;
            this.genre = genre;
            this.rating = rating;
            this.releaseDate = releaseDate;
            this.youtubeTrailerId = youtubeTrailerId;
            this.playUrl = playUrl;
            this.posterUrl = posterUrl;
            this.createdAt = createdAt;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getGenre() {
            return genre;
        }

        public void setGenre(String genre) {
            this.genre = genre;
        }

        public Double getRating() {
            return rating;
        }

        public void setRating(Double rating) {
            this.rating = rating;
        }

        public LocalDate getReleaseDate() {
            return releaseDate;
        }

        public void setReleaseDate(LocalDate releaseDate) {
            this.releaseDate = releaseDate;
        }

        public String getYoutubeTrailerId() {
            return youtubeTrailerId;
        }

        public void setYoutubeTrailerId(String youtubeTrailerId) {
            this.youtubeTrailerId = youtubeTrailerId;
        }

        public String getPlayUrl() {
            return playUrl;
        }

        public void setPlayUrl(String playUrl) {
            this.playUrl = playUrl;
        }

        public String getPosterUrl() {
            return posterUrl;
        }

        public void setPosterUrl(String posterUrl) {
            this.posterUrl = posterUrl;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(Instant createdAt) {
            this.createdAt = createdAt;
        }
    }
}