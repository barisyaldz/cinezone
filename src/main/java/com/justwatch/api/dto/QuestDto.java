package com.justwatch.api.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Görev. genre İngilizce saklanan değer, genreLabel Türkçesi.
 *
 * Kullanıcının görev listesinde: progress ham ilerleme (son hedefte kırpılır), target
 * üzerinde çalışılan seviyenin hedefi, currentLevel o seviyenin numarası (hepsi bittiyse
 * son seviye), completed tüm seviyeler bitti mi. Yönetim listesinde bu alanlar null,
 * target son seviyenin hedefi.
 */
public record QuestDto(
        Long id,
        String title,
        String description,
        String type,
        String typeLabel,
        String typeEmoji,
        String unit,
        String genre,
        String genreLabel,
        boolean active,
        LocalDateTime createdAt,
        List<Level> levels,
        int target,
        Integer currentLevel,
        Long progress,
        Boolean completed
) {

    /** completed yalnızca kullanıcının görev listesinde dolu. */
    public record Level(int levelNo, int target, TagDto rewardTag, Boolean completed) {}
}
