package com.justwatch.api.dto;

import java.time.LocalDateTime;

public class ReportDto {
    private Long id;
    private String reporterEmail;
    private String type;
    private Long targetId;
    private String targetPreview;
    private String link;
    private String message;
    private String status;
    private String resolvedByEmail;
    private String responseMessage;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;
    private Long reportedUserId;
    private String reportedUserName;

    public ReportDto(Long id, String reporterEmail, String type, Long targetId,
                     String targetPreview, String link, String message, String status,
                     String resolvedByEmail, String responseMessage,
                     LocalDateTime createdAt, LocalDateTime resolvedAt) {
        this.id = id;
        this.reporterEmail = reporterEmail;
        this.type = type;
        this.targetId = targetId;
        this.targetPreview = targetPreview;
        this.link = link;
        this.message = message;
        this.status = status;
        this.resolvedByEmail = resolvedByEmail;
        this.responseMessage = responseMessage;
        this.createdAt = createdAt;
        this.resolvedAt = resolvedAt;
    }

    public Long getId() { return id; }
    public String getReporterEmail() { return reporterEmail; }
    public String getType() { return type; }
    public Long getTargetId() { return targetId; }
    public String getTargetPreview() { return targetPreview; }
    public String getLink() { return link; }
    public String getMessage() { return message; }
    public String getStatus() { return status; }
    public String getResolvedByEmail() { return resolvedByEmail; }
    public String getResponseMessage() { return responseMessage; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public Long getReportedUserId() { return reportedUserId; }
    public void setReportedUserId(Long reportedUserId) { this.reportedUserId = reportedUserId; }
    public String getReportedUserName() { return reportedUserName; }
    public void setReportedUserName(String reportedUserName) { this.reportedUserName = reportedUserName; }
}
