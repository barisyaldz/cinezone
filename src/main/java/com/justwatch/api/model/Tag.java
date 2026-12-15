package com.justwatch.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Kullanıcıya verilebilen unvan/rozet (Discord'daki rol etiketleri gibi).
 * Adı, simgesi (emoji ya da yüklenmiş görsel) ve rengi adminler tarafından belirlenir.
 */
@Entity
@Table(name = "tags")
public class Tag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String name;

    @Column(length = 200)
    private String description;

    /** Emoji veya kısa metin simge (örn. "🎬"). imageUrl varsa o öncelikli gösterilir. */
    @Column(length = 16)
    private String icon;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    /** #RRGGBB */
    @Column(nullable = false, length = 7)
    private String color;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
