package com.justwatch.api.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(
        name = "video_likes",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_video_like_user_video",
                        columnNames = {"userId", "videoId"}
                )
        },
        // user_id için ayrı indekse gerek yok: yukarıdaki bileşik uniq kısıt onu kapsıyor.
        indexes = {
                // Video başına beğeni sayımı
                @Index(name = "ix_video_likes_video", columnList = "video_id"),
                // Trending: WHERE created_at >= ? GROUP BY video_id
                @Index(name = "ix_video_likes_created", columnList = "created_at")
        }
)
public class VideoLike {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private Long videoId;

    private Instant createdAt;


    public VideoLike() {
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getVideoId() {
        return videoId;
    }

    public void setVideoId(Long videoId) {
        this.videoId = videoId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
