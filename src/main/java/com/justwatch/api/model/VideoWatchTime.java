package com.justwatch.api.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Bir kullanıcının bir filmi GERÇEKTE ne kadar süre oynattığı (saniye).
 *
 * VideoProgress'teki konumdan farklıdır: konum ileri sarınca büyür, geri sarınca küçülür;
 * bu sayaç ise yalnızca film ekranda oynarken geçen gerçek zamanla artar. İleri sarma,
 * 2x hız ya da tekrar izleme konumla değil duvar saatiyle ölçülür. Görevler ve izleme
 * istatistikleri bu tabloyu kullanır.
 */
@Entity
@Table(name = "video_watch_time",
        uniqueConstraints = @UniqueConstraint(name = "uk_watch_time_user_video", columnNames = {"user_id", "video_id"}),
        indexes = @Index(name = "ix_watch_time_user_updated", columnList = "user_id, updated_at"))
public class VideoWatchTime {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "video_id", nullable = false)
    private Long videoId;

    @Column(name = "watched_seconds", nullable = false)
    private Long watchedSeconds = 0L;

    /** Son kredi zamanı; sunucu tarafı duvar saati kontrolü buna göre yapılır. */
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public VideoWatchTime() {}

    public VideoWatchTime(Long userId, Long videoId) {
        this.userId = userId;
        this.videoId = videoId;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getVideoId() { return videoId; }
    public Long getWatchedSeconds() { return watchedSeconds; }
    public void setWatchedSeconds(Long watchedSeconds) { this.watchedSeconds = watchedSeconds; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
