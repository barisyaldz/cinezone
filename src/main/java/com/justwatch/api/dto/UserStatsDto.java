package com.justwatch.api.dto;

public class UserStatsDto {
    private long totalWatchTimeMinutes;
    private long totalFilmsWatched;
    private String favoriteGenre;

    public long getTotalWatchTimeMinutes() { return totalWatchTimeMinutes; }
    public void setTotalWatchTimeMinutes(long totalWatchTimeMinutes) { this.totalWatchTimeMinutes = totalWatchTimeMinutes; }
    public long getTotalFilmsWatched() { return totalFilmsWatched; }
    public void setTotalFilmsWatched(long totalFilmsWatched) { this.totalFilmsWatched = totalFilmsWatched; }
    public String getFavoriteGenre() { return favoriteGenre; }
    public void setFavoriteGenre(String favoriteGenre) { this.favoriteGenre = favoriteGenre; }
}
