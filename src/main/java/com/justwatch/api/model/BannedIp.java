package com.justwatch.api.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * IP banında yasaklanan tek bir adres. Her satır, onu yasaklayan IP_BAN yaptırımına bağlıdır:
 * yaptırım kaldırılınca (revokedAt) adres de serbest kalır, ayrıca silmek gerekmez.
 * Kayıtlar silinmez; hangi adresin ne zaman, kimin yüzünden yasaklandığı geçmişte kalır.
 */
@Entity
@Table(name = "banned_ips", indexes = {
        @Index(name = "idx_banned_ips_ip", columnList = "ip_address"),
        @Index(name = "idx_banned_ips_sanction", columnList = "sanction_id")
})
public class BannedIp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ip_address", nullable = false, length = 64)
    private String ipAddress;

    @Column(name = "sanction_id", nullable = false)
    private Long sanctionId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public BannedIp() {}

    public BannedIp(String ipAddress, Long sanctionId, LocalDateTime createdAt) {
        this.ipAddress = ipAddress;
        this.sanctionId = sanctionId;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getIpAddress() { return ipAddress; }
    public Long getSanctionId() { return sanctionId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
