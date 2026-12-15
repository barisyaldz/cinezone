package com.justwatch.api.dto;

import java.time.Instant;

public class AdminUserWatchHistoryDto {
    private Long videoId;
    private String videoTitle;
    private String posterUrl;
    private Instant watchedAt;

    public AdminUserWatchHistoryDto(Long videoId, String videoTitle, String posterUrl, Instant watchedAt) {
        this.videoId = videoId;
        this.videoTitle = videoTitle;
        this.posterUrl = posterUrl;
        this.watchedAt = watchedAt;
    }

    public Long getVideoId() { return videoId; }
    public String getVideoTitle() { return videoTitle; }
    public String getPosterUrl() { return posterUrl; }
    public Instant getWatchedAt() { return watchedAt; }
}
