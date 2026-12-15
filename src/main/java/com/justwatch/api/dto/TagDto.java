package com.justwatch.api.dto;

import java.time.LocalDateTime;

/**
 * Unvan. userCount yalnızca yönetim listesinde dolu; assignedAt ve equipped yalnızca
 * bir kullanıcının unvanları listelenirken dolu (equipped: adının yanında kullandığı unvan).
 */
public record TagDto(
        Long id,
        String name,
        String description,
        String icon,
        String imageUrl,
        String color,
        Long userCount,
        LocalDateTime assignedAt,
        Boolean equipped
) {}
