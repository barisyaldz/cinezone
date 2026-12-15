package com.justwatch.api.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public class VideoRequestDto {

    @NotBlank(message = "Başlık zorunludur.")
    @Size(max = 200, message = "Başlık en fazla 200 karakter olabilir.")
    private String title;

    @Size(max = 1000, message = "Açıklama en fazla 1000 karakter olabilir.")
    private String description;

    @Size(max = 50, message = "Tür en fazla 50 karakter olabilir.")
    private String genre;

    @DecimalMin(value = "0.0", inclusive = true, message = "Puan 0,0 veya daha büyük olmalıdır.")
    @DecimalMax(value = "10.0", inclusive = true, message = "Puan en fazla 10,0 olabilir.")
    private Double rating;

    @PastOrPresent(message = "Yayın tarihi gelecekte olamaz.")
    private LocalDate releaseDate;

    // getters & setters
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getGenre() { return genre; }
    public void setGenre(String genre) { this.genre = genre; }

    public Double getRating() { return rating; }
    public void setRating(Double rating) { this.rating = rating; }

    public LocalDate getReleaseDate() { return releaseDate; }
    public void setReleaseDate(LocalDate releaseDate) { this.releaseDate = releaseDate; }

    private String localVideoPath;
    public String getLocalVideoPath() { return localVideoPath; }
    public void setLocalVideoPath(String localVideoPath) { this.localVideoPath = localVideoPath; }

    private Integer durationMinutes;
    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
}
