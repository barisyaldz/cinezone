package com.justwatch.api.model;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "watch_history",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_watch_history_user_video", columnNames = {"user_id", "video_id"})
        },
        indexes = {
                // İzleme geçmişi sayfası: WHERE user_id = ? ORDER BY watched_at DESC
                @Index(name = "ix_watch_history_user_watched", columnList = "user_id, watched_at")
        }
)
public class WatchHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "video_id", nullable = false)
    private Long videoId;

    @Column(name = "watched_at", nullable = false)
    private Instant watchedAt;

    public WatchHistory() {
        this.watchedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public Long getVideoId() { return videoId; }
    public void setVideoId(Long videoId) { this.videoId = videoId; }

    public Instant getWatchedAt() { return watchedAt; }
    public void setWatchedAt(Instant watchedAt) { this.watchedAt = watchedAt; }
}
