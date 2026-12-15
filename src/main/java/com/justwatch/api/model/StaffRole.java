package com.justwatch.api.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Ekip unvanı (Discord'daki rol gibi): "Moderasyon Ekibi", "Ödeme Ekibi"...
 * Admin ve site yöneticilerine site yöneticisi tarafından verilir. Her unvan bir veya daha
 * fazla destek kategorisinden sorumludur; yeni talep yalnızca o kategoriye bakan unvan
 * sahiplerine bildirilir.
 *
 * categories virgülle ayrılmış düz metin tutulur (@ElementCollection + @Enumerated değil):
 * Hibernate enum kolonlarına CHECK kısıtı koyuyor, yeni kategori eklemek kısıtı elle
 * düşürmeyi gerektiriyor (bkz. SchemaPatches).
 */
@Entity
@Table(name = "staff_roles")
public class StaffRole {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String name;

    /** #rrggbb */
    @Column(nullable = false, length = 7)
    private String color;

    @Column(length = 16)
    private String emoji;

    @Column(nullable = false, length = 300)
    private String categories = "";

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public StaffRole() {}

    public StaffRole(String name, String color, String emoji, Collection<SupportCategory> categories) {
        this.name = name;
        this.color = color;
        this.emoji = emoji;
        setCategorySet(categories);
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public Set<SupportCategory> getCategorySet() {
        Set<SupportCategory> out = EnumSet.noneOf(SupportCategory.class);
        if (categories == null || categories.isBlank()) return out;
        for (String c : categories.split(",")) {
            // Enum'dan kaldırılmış eski bir değer kaydı bozmasın.
            Arrays.stream(SupportCategory.values()).filter(v -> v.name().equals(c.trim())).findFirst().ifPresent(out::add);
        }
        return out;
    }

    public void setCategorySet(Collection<SupportCategory> set) {
        EnumSet<SupportCategory> sorted = set == null || set.isEmpty() ? EnumSet.noneOf(SupportCategory.class) : EnumSet.copyOf(set);
        this.categories = sorted.stream().map(Enum::name).collect(Collectors.joining(","));
    }

    public boolean covers(SupportCategory category) {
        return getCategorySet().contains(category);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public String getEmoji() { return emoji; }
    public void setEmoji(String emoji) { this.emoji = emoji; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
