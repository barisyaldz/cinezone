package com.justwatch.api.model;

import jakarta.persistence.*;

/** Bir ADMIN'in sorumlu olduğu destek kategorisi. SUPERADMIN tarafından atanır. */
@Entity
@Table(name = "staff_support_categories",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "category"}))
public class StaffSupportCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SupportCategory category;

    public StaffSupportCategory() {}

    public StaffSupportCategory(Long userId, SupportCategory category) {
        this.userId = userId;
        this.category = category;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public SupportCategory getCategory() { return category; }
}
