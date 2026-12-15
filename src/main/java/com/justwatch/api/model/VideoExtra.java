package com.justwatch.api.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Film sayfasında gösterilen ek TMDB bilgileri: yönetmen, oyuncular, yaş sınırı. Film başına bir satır;
 * TMDB'de bulunamayan film için de boş satır yazılır ki tekrar tekrar sorulmasın.
 * Aramada kullanılan Türkçe ve özgün adlar Video'dadır.
 */
@Entity
@Table(name = "video_extras")
public class VideoExtra {

    @Id
    @Column(name = "video_id")
    private Long videoId;

    @Column(length = 500)
    private String directors;

    /** Yaş sınırı: Türkiye'deki, yoksa ABD'deki (ör. "15+", "PG-13"). */
    @Column(length = 20)
    private String certification;

    /** [{name, character, photoPath}] */
    @Column(name = "cast_json", columnDefinition = "TEXT")
    private String castJson;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    public VideoExtra() {}

    public VideoExtra(Long videoId, String directors, String certification, String castJson, Instant fetchedAt) {
        this.videoId = videoId;
        this.directors = directors;
        this.certification = certification;
        this.castJson = castJson;
        this.fetchedAt = fetchedAt;
    }

    public Long getVideoId() { return videoId; }
    public String getDirectors() { return directors; }
    public String getCertification() { return certification; }
    public String getCastJson() { return castJson; }
    public Instant getFetchedAt() { return fetchedAt; }
}
