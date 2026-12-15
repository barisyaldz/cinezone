package com.justwatch.api.model;

import jakarta.persistence.*;

/** Bir ekip üyesinin (ADMIN / SUPERADMIN) taşıdığı ekip unvanı. */
@Entity
@Table(name = "user_staff_roles",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "role_id"}),
        indexes = @Index(name = "idx_user_staff_roles_role", columnList = "role_id"))
public class UserStaffRole {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "role_id", nullable = false)
    private Long roleId;

    public UserStaffRole() {}

    public UserStaffRole(Long userId, Long roleId) {
        this.userId = userId;
        this.roleId = roleId;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getRoleId() { return roleId; }
}
