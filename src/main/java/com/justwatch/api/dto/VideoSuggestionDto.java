package com.justwatch.api.dto;

public class VideoSuggestionDto {
    private Long id;
    private String title;
    private String posterUrl;
    /** Türkçe ya da özgün ad; sitedeki addan farklıysa. */
    private String otherTitle;

    public VideoSuggestionDto() {}

    public VideoSuggestionDto(Long id, String title, String posterPath, String localTitle, String originalTitle) {
        this(id, title, posterPath);
        this.otherTitle = localTitle != null && !localTitle.equalsIgnoreCase(title) ? localTitle
                : originalTitle != null && !originalTitle.equalsIgnoreCase(title) ? originalTitle : null;
    }

    public VideoSuggestionDto(Long id, String title, String posterPath) {
        this.id = id;
        this.title = title;
        this.posterUrl = posterPath != null && !posterPath.isBlank()
                ? "https://image.tmdb.org/t/p/w92" + posterPath
                : null;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getPosterUrl() { return posterUrl; }
    public String getOtherTitle() { return otherTitle; }
}
