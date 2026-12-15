package com.justwatch.api.dto;

import java.time.Instant;
import java.time.LocalDate;

public class VideoCardResponseDto {

    private Long id;
    private String title;
    private String description;
    private String genre;
    private Double rating;
    private LocalDate releaseDate;

    private String youtubeTrailerId;
    private String playUrl;
    private String posterUrl;

    private Instant createdAt;
    private String localVideoUrl;
    private Integer durationMinutes;

    public VideoCardResponseDto() {
    }

    public VideoCardResponseDto(
            Long id,
            String title,
            String description,
            String genre,
            Double rating,
            LocalDate releaseDate,
            String youtubeTrailerId,
            String playUrl,
            String posterUrl,
            Instant createdAt
    ) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.genre = genre;
        this.rating = rating;
        this.releaseDate = releaseDate;
        this.youtubeTrailerId = youtubeTrailerId;
        this.playUrl = playUrl;
        this.posterUrl = posterUrl;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getYoutubeTrailerId() {
        return youtubeTrailerId;
    }

    public void setYoutubeTrailerId(String youtubeTrailerId) {
        this.youtubeTrailerId = youtubeTrailerId;
    }

    public String getPlayUrl() {
        return playUrl;
    }

    public void setPlayUrl(String playUrl) {
        this.playUrl = playUrl;
    }

    public String getPosterUrl() {
        return posterUrl;
    }

    public void setPosterUrl(String posterUrl) {
        this.posterUrl = posterUrl;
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

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public String getLocalVideoUrl() { return localVideoUrl; }
    public void setLocalVideoUrl(String localVideoUrl) { this.localVideoUrl = localVideoUrl; }

    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
}