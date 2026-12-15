package com.justwatch.api.dto;

import java.time.LocalDateTime;
import java.util.List;

public class UserProfileDto {

    private Long id;
    private String displayName;
    private String title;
    private LocalDateTime createdAt;
    private long ratingCount;
    private long commentCount;
    private long likeCount;
    private List<RecentRatingDto> recentRatings;
    private List<MustWatchItemDto> mustWatchList;
    /** Adminlerin verdiği unvanlar. */
    private List<TagDto> tags = List.of();

    public UserProfileDto() {}

    public UserProfileDto(Long id, String displayName, String title, LocalDateTime createdAt,
                          long ratingCount, long commentCount, long likeCount,
                          List<RecentRatingDto> recentRatings,
                          List<MustWatchItemDto> mustWatchList) {
        this.id = id;
        this.displayName = displayName;
        this.title = title;
        this.createdAt = createdAt;
        this.ratingCount = ratingCount;
        this.commentCount = commentCount;
        this.likeCount = likeCount;
        this.recentRatings = recentRatings;
        this.mustWatchList = mustWatchList;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public long getRatingCount() { return ratingCount; }
    public void setRatingCount(long ratingCount) { this.ratingCount = ratingCount; }
    public long getCommentCount() { return commentCount; }
    public void setCommentCount(long commentCount) { this.commentCount = commentCount; }
    public long getLikeCount() { return likeCount; }
    public void setLikeCount(long likeCount) { this.likeCount = likeCount; }
    public List<TagDto> getTags() { return tags; }
    public void setTags(List<TagDto> tags) { this.tags = tags; }
    public List<RecentRatingDto> getRecentRatings() { return recentRatings; }
    public void setRecentRatings(List<RecentRatingDto> recentRatings) { this.recentRatings = recentRatings; }
    public List<MustWatchItemDto> getMustWatchList() { return mustWatchList; }
    public void setMustWatchList(List<MustWatchItemDto> mustWatchList) { this.mustWatchList = mustWatchList; }

    public static class RecentRatingDto {
        private Long videoId;
        private String videoTitle;
        private String posterUrl;
        private Integer rating;

        public RecentRatingDto() {}
        public RecentRatingDto(Long videoId, String videoTitle, String posterUrl, Integer rating) {
            this.videoId = videoId; this.videoTitle = videoTitle;
            this.posterUrl = posterUrl; this.rating = rating;
        }
        public Long getVideoId() { return videoId; }
        public void setVideoId(Long videoId) { this.videoId = videoId; }
        public String getVideoTitle() { return videoTitle; }
        public void setVideoTitle(String videoTitle) { this.videoTitle = videoTitle; }
        public String getPosterUrl() { return posterUrl; }
        public void setPosterUrl(String posterUrl) { this.posterUrl = posterUrl; }
        public Integer getRating() { return rating; }
        public void setRating(Integer rating) { this.rating = rating; }
    }
}
