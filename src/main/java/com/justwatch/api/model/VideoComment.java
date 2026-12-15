package com.justwatch.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "video_comments",
        indexes = {
                // Video detay sayfası: WHERE video_id = ? ORDER BY created_at DESC
                @Index(name = "ix_video_comments_video_created", columnList = "video_id, created_at"),
                // Yanıtlar ve yanıt sayımı: WHERE parent_id IN (...)
                @Index(name = "ix_video_comments_parent", columnList = "parent_id"),
                // Kullanıcının yorumları / sayımı / toplu silme
                @Index(name = "ix_video_comments_user", columnList = "user_id")
        }
)
public class VideoComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

   
    @Column(name = "user_id", nullable = false)
    private Long userId;

 
    @Column(name = "video_id", nullable = false)
    private Long videoId;

    @Column(nullable = false, length = 2000)
    private String comment;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(name = "is_edited", nullable = false)
    private Boolean isEdited = false;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /**
     * Gereksiz/anlamsız yorum mu (bkz. CommentQualityClassifier). Gereksiz yorum yayınlanır
     * ama görev ilerlemesine sayılmaz. null = değerlendirilmemiş (kural gelmeden önceki
     * yorumlar); sayımda geçerli kabul edilir.
     */
    @Column(name = "low_quality")
    private Boolean lowQuality;

    /** Gereksiz bulunma nedeni (yönetici için). */
    @Column(name = "quality_reason", length = 120)
    private String qualityReason;

    /** Kararı veren sınıflandırıcı, örn. "rules-v1"; model gelince eski kararlar buna göre yenilenir. */
    @Column(name = "quality_source", length = 40)
    private String qualitySource;

    /** Admin "spoiler içeriyor" diye işaretledi: arayüz yorumu bulanık gösterir. */
    @Column(name = "spoiler")
    private Boolean spoiler;

    @Column(name = "spoiler_marked_by")
    private Long spoilerMarkedBy;

    public VideoComment() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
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

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public Boolean getIsEdited() { return isEdited; }
    public void setIsEdited(Boolean isEdited) { this.isEdited = isEdited; }

    public Boolean getLowQuality() { return lowQuality; }
    public void setLowQuality(Boolean lowQuality) { this.lowQuality = lowQuality; }
    public String getQualityReason() { return qualityReason; }
    public void setQualityReason(String qualityReason) { this.qualityReason = qualityReason; }
    public String getQualitySource() { return qualitySource; }
    public void setQualitySource(String qualitySource) { this.qualitySource = qualitySource; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isSpoiler() { return Boolean.TRUE.equals(spoiler); }
    public void setSpoiler(boolean spoiler) { this.spoiler = spoiler; }
    public Long getSpoilerMarkedBy() { return spoilerMarkedBy; }
    public void setSpoilerMarkedBy(Long spoilerMarkedBy) { this.spoilerMarkedBy = spoilerMarkedBy; }
}
