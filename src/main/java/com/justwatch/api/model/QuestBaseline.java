package com.justwatch.api.model;

import jakarta.persistence.*;

/**
 * Görev ilerlemesinin başlangıç noktası: ilerleme = ölçü - baseline. Görev aktifleşince
 * her kullanıcının o anki ölçüsü yazılır, böylece görevden önceki aktivite sayılmaz.
 * Görev pasife alınınca o ana kadarki ilerleme {@link #frozenProgress}'te dondurulur;
 * tekrar aktifleşince baseline = ölçü - frozenProgress yapılır (pasifken yapılanlar sayılmaz).
 * Satırı olmayan kullanıcının baseline'ı 0'dır (bu mekanizmadan önce aktif olan görevler).
 */
@Entity
@Table(name = "quest_baselines",
        uniqueConstraints = @UniqueConstraint(columnNames = {"quest_id", "user_id"}),
        indexes = @Index(name = "idx_quest_baselines_user", columnList = "user_id"))
public class QuestBaseline {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "quest_id", nullable = false)
    private Long questId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Long baseline = 0L;

    /** Görev pasifken dondurulmuş ilerleme; görev aktifken null. */
    @Column(name = "frozen_progress")
    private Long frozenProgress;

    public QuestBaseline() {}

    public QuestBaseline(Long questId, Long userId) {
        this.questId = questId;
        this.userId = userId;
    }

    public Long getId() { return id; }
    public Long getQuestId() { return questId; }
    public Long getUserId() { return userId; }
    public long getBaseline() { return baseline == null ? 0 : baseline; }
    public void setBaseline(long baseline) { this.baseline = baseline; }
    public Long getFrozenProgress() { return frozenProgress; }
    public void setFrozenProgress(Long frozenProgress) { this.frozenProgress = frozenProgress; }
}
