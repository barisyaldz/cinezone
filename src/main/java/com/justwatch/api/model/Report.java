package com.justwatch.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "report",
        indexes = {
                // Admin bildirim listesi: WHERE status = ? ORDER BY created_at DESC
                @Index(name = "ix_report_status_created", columnList = "status, created_at")
        }
)
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reporter_id", nullable = false)
    private Long reporterId;

    @Column(name = "reporter_email", length = 200)
    private String reporterEmail;

    @Column(nullable = false, length = 20)
    private String type; 

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "target_preview", length = 500)
    private String targetPreview;

    @Column(name = "link", length = 300)
    private String link;

    /** Bildirilen içeriğin sahibi (yorum yazarı / mesaj gönderen); film bildiriminde null. */
    @Column(name = "reported_user_id")
    private Long reportedUserId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(nullable = false, length = 20)
    private String status; 

    @Column(name = "resolved_by_id")
    private Long resolvedById;

    @Column(name = "resolved_by_email", length = 200)
    private String resolvedByEmail;

    @Column(name = "response_message", columnDefinition = "TEXT")
    private String responseMessage;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (status == null) status = "PENDING";
    }

    public Long getId() { return id; }
    public Long getReporterId() { return reporterId; }
    public String getReporterEmail() { return reporterEmail; }
    public String getType() { return type; }
    public Long getTargetId() { return targetId; }
    public String getTargetPreview() { return targetPreview; }
    public String getLink() { return link; }
    public Long getReportedUserId() { return reportedUserId; }
    public void setReportedUserId(Long reportedUserId) { this.reportedUserId = reportedUserId; }
    public String getMessage() { return message; }
    public String getStatus() { return status; }
    public Long getResolvedById() { return resolvedById; }
    public String getResolvedByEmail() { return resolvedByEmail; }
    public String getResponseMessage() { return responseMessage; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }

    public void setId(Long id) { this.id = id; }
    public void setReporterId(Long reporterId) { this.reporterId = reporterId; }
    public void setReporterEmail(String reporterEmail) { this.reporterEmail = reporterEmail; }
    public void setType(String type) { this.type = type; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public void setTargetPreview(String targetPreview) { this.targetPreview = targetPreview; }
    public void setLink(String link) { this.link = link; }
    public void setMessage(String message) { this.message = message; }
    public void setStatus(String status) { this.status = status; }
    public void setResolvedById(Long resolvedById) { this.resolvedById = resolvedById; }
    public void setResolvedByEmail(String resolvedByEmail) { this.resolvedByEmail = resolvedByEmail; }
    public void setResponseMessage(String responseMessage) { this.responseMessage = responseMessage; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
}
