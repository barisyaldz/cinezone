package com.justwatch.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Adminlerin oluşturduğu, tüm kullanıcılara açık görev (örn. "20 yorum yap").
 * Hedefler ve ödül unvanları seviyelerde (QuestLevel) tutulur; tek seviyeli görevde bir seviye vardır.
 */
@Entity
@Table(name = "quests")
public class Quest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String title;

    @Column(length = 300)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private QuestType type;

    /**
     * Son seviyenin hedefi (WATCH_HOURS için saat, diğerlerinde adet). Seviyelerle
     * birlikte güncellenir; sıralama/özet için tutulur, ilerleme seviyelerden hesaplanır.
     */
    @Column(nullable = false)
    private Integer target;

    /**
     * İsteğe bağlı film türü filtresi (Video.genre içinde geçen değer, örn. "Horror").
     * null ise tüm filmler sayılır.
     */
    @Column(length = 60)
    private String genre;

    /** Pasif görev kullanıcılara gösterilmez. */
    @Column(nullable = false)
    private Boolean active = true;

    /**
     * Kullanıcılara "Yeni görev" bildiriminin gittiği an. Pasif oluşturulan görev ilk kez
     * aktifleştirildiğinde duyurulur; sonraki pasif/aktif geçişlerinde tekrar bildirim gitmez.
     */
    @Column(name = "announced_at")
    private LocalDateTime announcedAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (active == null) active = true;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public QuestType getType() { return type; }
    public void setType(QuestType type) { this.type = type; }
    public Integer getTarget() { return target; }
    public void setTarget(Integer target) { this.target = target; }
    public String getGenre() { return genre; }
    public void setGenre(String genre) { this.genre = genre; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public LocalDateTime getAnnouncedAt() { return announcedAt; }
    public void setAnnouncedAt(LocalDateTime announcedAt) { this.announcedAt = announcedAt; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
