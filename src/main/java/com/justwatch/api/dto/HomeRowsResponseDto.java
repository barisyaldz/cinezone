package com.justwatch.api.dto;

import java.util.ArrayList;
import java.util.List;

public class HomeRowsResponseDto {

    private VideoCardResponseDto hero;
    private List<HomeRowDto> rows = new ArrayList<>();

    public HomeRowsResponseDto() {
    }

    public HomeRowsResponseDto(VideoCardResponseDto hero, List<HomeRowDto> rows) {
        this.hero = hero;
        this.rows = rows != null ? rows : new ArrayList<>();
    }

    public VideoCardResponseDto getHero() { return hero; }
    public void setHero(VideoCardResponseDto hero) { this.hero = hero; }

    public List<HomeRowDto> getRows() { return rows; }
    public void setRows(List<HomeRowDto> rows) { this.rows = rows != null ? rows : new ArrayList<>(); }

    public static class HomeRowDto {
        private String title;
        private String type;
        private String genre;
        private List<VideoCardResponseDto> items = new ArrayList<>();

        public HomeRowDto() {
        }

        public HomeRowDto(String title, String type, String genre, List<VideoCardResponseDto> items) {
            this.title = title;
            this.type = type;
            this.genre = genre;
            this.items = items != null ? items : new ArrayList<>();
        }

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }

        public String getType() { return type; }
        public void setType(String type) { this.type = type; }

        public String getGenre() { return genre; }
        public void setGenre(String genre) { this.genre = genre; }

        public List<VideoCardResponseDto> getItems() { return items; }
        public void setItems(List<VideoCardResponseDto> items) { this.items = items != null ? items : new ArrayList<>(); }
    }
}
