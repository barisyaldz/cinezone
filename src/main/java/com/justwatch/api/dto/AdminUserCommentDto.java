package com.justwatch.api.dto;

import java.time.LocalDateTime;

public class AdminUserCommentDto {
    private Long id;
    private Long videoId;
    private String videoTitle;
    private String comment;
    private boolean reply;
    private LocalDateTime createdAt;

    public AdminUserCommentDto(Long id, Long videoId, String videoTitle, String comment, boolean reply, LocalDateTime createdAt) {
        this.id = id;
        this.videoId = videoId;
        this.videoTitle = videoTitle;
        this.comment = comment;
        this.reply = reply;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getVideoId() { return videoId; }
    public String getVideoTitle() { return videoTitle; }
    public String getComment() { return comment; }
    public boolean isReply() { return reply; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
