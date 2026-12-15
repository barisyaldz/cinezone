package com.justwatch.api.dto;

import java.time.Instant;

public class WatchHistoryItemDto {

    private VideoCardResponseDto video;
    private Instant watchedAt;

    public WatchHistoryItemDto() {
    }

    public WatchHistoryItemDto(VideoCardResponseDto video, Instant watchedAt) {
        this.video = video;
        this.watchedAt = watchedAt;
    }

    public VideoCardResponseDto getVideo() { return video; }
    public void setVideo(VideoCardResponseDto video) { this.video = video; }

    public Instant getWatchedAt() { return watchedAt; }
    public void setWatchedAt(Instant watchedAt) { this.watchedAt = watchedAt; }
}
