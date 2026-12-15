package com.justwatch.api.service;

import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;
import static com.justwatch.api.service.AuditService.change;
import static com.justwatch.api.service.AuditService.detail;

import com.justwatch.api.repository.QuestRepository;
import com.justwatch.api.repository.VideoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Film türleri "Action, Drama" biçiminde tek metin olarak tutulur; toplu değişiklik buradan yapılır. */
@Service
public class GenreService {

    private static final int MAX_LENGTH = 60;

    private final VideoRepository videoRepository;
    private final QuestRepository questRepository;
    private final AuditService auditService;

    public GenreService(VideoRepository videoRepository, QuestRepository questRepository,
                        AuditService auditService) {
        this.videoRepository = videoRepository;
        this.questRepository = questRepository;
        this.auditService = auditService;
    }

    /**
     * Türü bütün filmlerde değiştirir; film zaten yeni türe de sahipse ikisi birleşir. Yalnız tam
     * eşleşen tür değişir ("War" aranırken "Warfare" bozulmaz). Türe bağlı görevler de güncellenir.
     *
     * @return değişen film sayısı
     */
    @Transactional
    public int replace(String oldGenre, String newGenre) {
        String from = require(oldGenre, "Eski tür adı zorunludur.");
        String to = require(newGenre, "Yeni tür adı zorunludur.");
        if (to.contains(",")) throw new IllegalArgumentException("Tür adında virgül kullanılamaz.");
        if (to.length() > MAX_LENGTH) throw new IllegalArgumentException("Tür adı en fazla " + MAX_LENGTH + " karakter olabilir.");
        if (from.equals(to)) return 0;

        int updated = 0;
        for (String current : videoRepository.findAllDistinctGenres()) {
            String next = replaceIn(current, from, to);
            if (!next.equals(current) && hasGenre(current, from)) {
                updated += videoRepository.updateGenre(current, next);
            }
        }
        questRepository.updateGenre(from.toLowerCase(Locale.ROOT), to);
        auditService.record(AuditAction.GENRE_REPLACE, AuditTarget.of("GENRE", null, to),
                change("Tür adı", from, to), detail("Değişen film", updated));
        return updated;
    }

    private static boolean hasGenre(String genres, String name) {
        return Arrays.stream(genres.split(",")).anyMatch(g -> g.trim().equalsIgnoreCase(name));
    }

    static String replaceIn(String genres, String from, String to) {
        Set<String> out = Arrays.stream(genres.split(","))
                .map(String::trim)
                .filter(g -> !g.isEmpty())
                .map(g -> g.equalsIgnoreCase(from) ? to : g)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return String.join(", ", out);
    }

    private static String require(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        return value.trim();
    }
}
