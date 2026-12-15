package com.justwatch.api.dto;

import java.time.LocalDateTime;

public class MustWatchItemDto {
    private Long videoId;
    private String videoTitle;
    private String posterUrl;
    private LocalDateTime addedAt;

    public MustWatchItemDto(Long videoId, String videoTitle, String posterUrl, LocalDateTime addedAt) {
        this.videoId = videoId;
        this.videoTitle = videoTitle;
        this.posterUrl = posterUrl;
        this.addedAt = addedAt;
    }

    public Long getVideoId() { return videoId; }
    public String getVideoTitle() { return videoTitle; }
    public String getPosterUrl() { return posterUrl; }
    public LocalDateTime getAddedAt() { return addedAt; }
}
