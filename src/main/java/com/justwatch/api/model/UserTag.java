package com.justwatch.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_tags",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "tag_id"}),
        indexes = @Index(name = "idx_user_tags_tag", columnList = "tag_id"))
public class UserTag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "tag_id", nullable = false)
    private Long tagId;

    /** Atayan admin. Otomatik atamalarda (ileride) null olacak. */
    @Column(name = "assigned_by")
    private Long assignedBy;

    @Column(name = "assigned_at", nullable = false)
    private LocalDateTime assignedAt;

    /** Kullanıcının adının yanında gösterdiği unvan; kullanıcı başına en fazla bir tane. */
    @Column(name = "equipped")
    private Boolean equipped = false;

    public UserTag() {}

    public UserTag(Long userId, Long tagId, Long assignedBy) {
        this.userId = userId;
        this.tagId = tagId;
        this.assignedBy = assignedBy;
    }

    @PrePersist
    protected void onCreate() {
        if (assignedAt == null) assignedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getTagId() { return tagId; }
    public Long getAssignedBy() { return assignedBy; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public boolean isEquipped() { return Boolean.TRUE.equals(equipped); }
    public void setEquipped(boolean equipped) { this.equipped = equipped; }
}
