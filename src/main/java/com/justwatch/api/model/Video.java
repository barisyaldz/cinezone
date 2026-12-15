package com.justwatch.api.model;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;

@Entity
// Oynatıcı film boyunca çok sayıda parça ister; her parçada dosya adı bu indeksle doğrulanır.
@Table(indexes = @Index(name = "idx_video_local_video_path", columnList = "localVideoPath"))
public class Video {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(unique = true)
    private Long tmdbId;
    @Column(nullable = false, length = 200)
    private String title;
    @Column(columnDefinition = "TEXT")
    private String description;
    @Column(length = 500)
    private String genre;
    private Double rating;
    private LocalDate releaseDate;
    @Column(length = 50)
    private String youtubeTrailerId;
    @Column(length = 255)
    private String posterPath;
    @Column(length = 255)
    private String backdropPath;
    private Integer durationMinutes;
    @Column(length = 500)
    private String localVideoPath;

    /** TMDB'deki Türkçe ve özgün ad; VideoExtraService doldurur. Arama bunlara da bakar. */
    @Column(name = "local_title")
    private String localTitle;
    @Column(name = "original_title")
    private String originalTitle;

    public String getLocalTitle() { return localTitle; }
    public void setLocalTitle(String localTitle) { this.localTitle = localTitle; }
    public String getOriginalTitle() { return originalTitle; }
    public void setOriginalTitle(String originalTitle) { this.originalTitle = originalTitle; }

    private Instant createdAt;
    
    public Video() {
        this.createdAt = Instant.now();
    }
    public Long getId() {
        return id;
    }

    public Long getTmdbId() {
        return tmdbId;
    }

    public void setTmdbId(Long tmdbId) {
        this.tmdbId = tmdbId;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getGenre() {
        return genre;
    }

    public void setGenre(String genre) {
        this.genre = genre;
    }

    public Double getRating() {
        return rating;
    }

    public void setRating(Double rating) {
        this.rating = rating;
    }

    public LocalDate getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(LocalDate releaseDate) {
        this.releaseDate = releaseDate;
    }

    public String getYoutubeTrailerId() {
        return youtubeTrailerId;
    }

    public void setYoutubeTrailerId(String youtubeTrailerId) {
        this.youtubeTrailerId = youtubeTrailerId;
    }

    public String getPosterPath() {
        return posterPath;
    }

    public void setPosterPath(String posterPath) {
        this.posterPath = posterPath;
    }

    public String getBackdropPath() {
        return backdropPath;
    }

    public void setBackdropPath(String backdropPath) {
        this.backdropPath = backdropPath;
    }

    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }

    public String getLocalVideoPath() {
        return localVideoPath;
    }

    public void setLocalVideoPath(String localVideoPath) {
        this.localVideoPath = localVideoPath;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}