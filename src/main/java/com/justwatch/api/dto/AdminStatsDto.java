package com.justwatch.api.dto;

public class AdminStatsDto {

    private long totalUsers;
    private long enabledUsers;
    private long disabledUsers;
    private long adminUsers;
    private long totalVideos;
    private long totalComments;
    private long totalLikes;
    private long totalRatings;
    private long totalWatchlistItems;
    private long totalProgressRecords;
    private long totalWatchHistoryRecords;

    public AdminStatsDto() {
    }

    public long getTotalUsers() { return totalUsers; }
    public void setTotalUsers(long totalUsers) { this.totalUsers = totalUsers; }

    public long getEnabledUsers() { return enabledUsers; }
    public void setEnabledUsers(long enabledUsers) { this.enabledUsers = enabledUsers; }

    public long getDisabledUsers() { return disabledUsers; }
    public void setDisabledUsers(long disabledUsers) { this.disabledUsers = disabledUsers; }

    public long getAdminUsers() { return adminUsers; }
    public void setAdminUsers(long adminUsers) { this.adminUsers = adminUsers; }

    public long getTotalVideos() { return totalVideos; }
    public void setTotalVideos(long totalVideos) { this.totalVideos = totalVideos; }

    public long getTotalComments() { return totalComments; }
    public void setTotalComments(long totalComments) { this.totalComments = totalComments; }

    public long getTotalLikes() { return totalLikes; }
    public void setTotalLikes(long totalLikes) { this.totalLikes = totalLikes; }

    public long getTotalRatings() { return totalRatings; }
    public void setTotalRatings(long totalRatings) { this.totalRatings = totalRatings; }

    public long getTotalWatchlistItems() { return totalWatchlistItems; }
    public void setTotalWatchlistItems(long totalWatchlistItems) { this.totalWatchlistItems = totalWatchlistItems; }

    public long getTotalProgressRecords() { return totalProgressRecords; }
    public void setTotalProgressRecords(long totalProgressRecords) { this.totalProgressRecords = totalProgressRecords; }

    public long getTotalWatchHistoryRecords() { return totalWatchHistoryRecords; }
    public void setTotalWatchHistoryRecords(long totalWatchHistoryRecords) { this.totalWatchHistoryRecords = totalWatchHistoryRecords; }
}
