package com.justwatch.api.dto;

import java.time.LocalDateTime;

public class VideoCommentResponseDto {

    private Long id;
    private Long userId;
    private String userDisplayName;
    private String userAvatarUrl;
    private String comment;
    private Long parentId;
    private Boolean isEdited;
    private LocalDateTime updatedAt;
    private LocalDateTime createdAt;
    private long likeCount;
    private long replyCount;
    private boolean likedByMe;
    private boolean spoiler;

    public VideoCommentResponseDto() {
    }

    public VideoCommentResponseDto(
            Long id, Long userId, String userDisplayName, String userAvatarUrl,
            String comment, Long parentId, Boolean isEdited,
            LocalDateTime updatedAt, LocalDateTime createdAt,
            long likeCount, long replyCount, boolean likedByMe
    ) {
        this.id = id;
        this.userId = userId;
        this.userDisplayName = userDisplayName;
        this.userAvatarUrl = userAvatarUrl;
        this.comment = comment;
        this.parentId = parentId;
        this.isEdited = isEdited;
        this.updatedAt = updatedAt;
        this.createdAt = createdAt;
        this.likeCount = likeCount;
        this.replyCount = replyCount;
        this.likedByMe = likedByMe;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUserDisplayName() { return userDisplayName; }
    public void setUserDisplayName(String userDisplayName) { this.userDisplayName = userDisplayName; }

    public String getUserAvatarUrl() { return userAvatarUrl; }
    public void setUserAvatarUrl(String userAvatarUrl) { this.userAvatarUrl = userAvatarUrl; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public Boolean getIsEdited() { return isEdited; }
    public void setIsEdited(Boolean isEdited) { this.isEdited = isEdited; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public long getLikeCount() { return likeCount; }
    public void setLikeCount(long likeCount) { this.likeCount = likeCount; }

    public long getReplyCount() { return replyCount; }
    public void setReplyCount(long replyCount) { this.replyCount = replyCount; }

    public boolean isLikedByMe() { return likedByMe; }
    public void setLikedByMe(boolean likedByMe) { this.likedByMe = likedByMe; }

    public boolean isSpoiler() { return spoiler; }
    public void setSpoiler(boolean spoiler) { this.spoiler = spoiler; }

    /** Yorumun spoiler işaretini DTO'ya taşır; tüm yorum uçları bunu çağırır. */
    public VideoCommentResponseDto withSpoiler(boolean spoiler) {
        this.spoiler = spoiler;
        return this;
    }
}
