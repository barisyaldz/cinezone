package com.justwatch.api.model;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;

/**
 * Bir yönetici işleminin değişmez kaydı. Adlar işlem anındaki haliyle kopyalanır: yönetici ya da
 * hedef sonradan silinse bile kimin kime ne yaptığı okunabilir. Uygulamada silme ve düzenleme yolu yoktur.
 */
@Entity
@Immutable
@Table(name = "audit_logs", indexes = {
        @Index(name = "idx_audit_logs_created", columnList = "created_at"),
        @Index(name = "idx_audit_logs_actor", columnList = "actor_id, created_at"),
        @Index(name = "idx_audit_logs_subject", columnList = "subject_user_id, created_at")
})
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** İşlemi yapan; null ise sistem. */
    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_name", nullable = false, length = 100)
    private String actorName;

    @Column(name = "actor_email")
    private String actorEmail;

    @Column(name = "actor_role", length = 20)
    private String actorRole;

    /** AuditAction adı. @Enumerated değil: Hibernate'in CHECK kısıtı yeni işlem eklemeyi engellerdi. */
    @Column(nullable = false, length = 40)
    private String action;

    /** USER, VIDEO, COMMENT, REPORT, TICKET, TAG, QUEST, STAFF_ROLE... */
    @Column(name = "target_type", length = 20)
    private String targetType;

    @Column(name = "target_id")
    private Long targetId;

    @Column(name = "target_label", length = 300)
    private String targetLabel;

    /** İşlemden etkilenen kullanıcı (yorumu silinen, yasaklanan, unvan verilen...). */
    @Column(name = "subject_user_id")
    private Long subjectUserId;

    /** Satır satır "Alan: değer" ya da "Alan: eski → yeni". */
    @Column(columnDefinition = "TEXT")
    private String details;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public AuditLog() {}

    public AuditLog(User actor, AuditAction action, AuditTarget target, String details, String ipAddress,
                    LocalDateTime createdAt) {
        this.actorId = actor == null ? null : actor.getId();
        this.actorName = actor == null ? "Sistem" : cut(actor.getDisplayName(), 100);
        this.actorEmail = actor == null ? null : actor.getEmail();
        this.actorRole = actor == null ? null : actor.getRole();
        this.action = action.name();
        if (target != null) {
            this.targetType = target.type();
            this.targetId = target.id();
            this.targetLabel = cut(target.label(), 300);
            this.subjectUserId = target.subjectUserId();
        }
        this.details = details;
        this.ipAddress = ipAddress;
        this.createdAt = createdAt;
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    public Long getId() { return id; }
    public Long getActorId() { return actorId; }
    public String getActorName() { return actorName; }
    public String getActorEmail() { return actorEmail; }
    public String getActorRole() { return actorRole; }
    public String getAction() { return action; }
    public String getTargetType() { return targetType; }
    public Long getTargetId() { return targetId; }
    public String getTargetLabel() { return targetLabel; }
    public Long getSubjectUserId() { return subjectUserId; }
    public String getDetails() { return details; }
    public String getIpAddress() { return ipAddress; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
