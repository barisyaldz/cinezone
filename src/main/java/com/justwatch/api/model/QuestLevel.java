package com.justwatch.api.model;

import jakarta.persistence.*;

/**
 * Seviyeli görevin bir basamağı (örn. "Sinemasever" görevinin 2. seviyesi: 50 saat).
 * Tek seviyeli görevler de bir satırla temsil edilir.
 */
@Entity
@Table(name = "quest_levels",
        uniqueConstraints = @UniqueConstraint(columnNames = {"quest_id", "level_no"}),
        indexes = @Index(name = "idx_quest_levels_reward_tag", columnList = "reward_tag_id"))
public class QuestLevel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "quest_id", nullable = false)
    private Long questId;

    /** 1'den başlar. */
    @Column(name = "level_no", nullable = false)
    private Integer levelNo;

    @Column(nullable = false)
    private Integer target;

    /** Bu seviyeyi tamamlayana verilen unvan (isteğe bağlı). */
    @Column(name = "reward_tag_id")
    private Long rewardTagId;

    public QuestLevel() {}

    public QuestLevel(Long questId, int levelNo, int target, Long rewardTagId) {
        this.questId = questId;
        this.levelNo = levelNo;
        this.target = target;
        this.rewardTagId = rewardTagId;
    }

    public Long getId() { return id; }
    public Long getQuestId() { return questId; }
    public Integer getLevelNo() { return levelNo; }
    public Integer getTarget() { return target; }
    public Long getRewardTagId() { return rewardTagId; }
    public void setRewardTagId(Long rewardTagId) { this.rewardTagId = rewardTagId; }
}
