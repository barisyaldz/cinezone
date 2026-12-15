package com.justwatch.api.dto;

import java.time.LocalDateTime;

public class NotificationDto {
    private Long id;
    private String type;
    private String title;
    private String message;
    private boolean read;
    private LocalDateTime createdAt;
    private Long relatedId;
    private String link;

    public NotificationDto(Long id, String type, String title, String message,
                           boolean read, LocalDateTime createdAt, Long relatedId, String link) {
        this.id = id;
        this.type = type;
        this.title = title;
        this.message = message;
        this.read = read;
        this.createdAt = createdAt;
        this.relatedId = relatedId;
        this.link = link;
    }

    public Long getId() { return id; }
    public String getType() { return type; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public boolean isRead() { return read; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Long getRelatedId() { return relatedId; }
    public String getLink() { return link; }
}
