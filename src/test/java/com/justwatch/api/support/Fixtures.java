package com.justwatch.api.support;

import com.justwatch.api.model.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Test verisi üretici.
 *
 * Amaç: her testin kendi kurulum gürültüsünü taşımaması. Testin okunurken
 * "neyi doğruluyor" sorusuna cevap vermesi için, alakasız alanlar burada
 * makul varsayılanlarla doldurulur; test sadece önemsediği alanı değiştirir.
 */
public final class Fixtures {

    private Fixtures() {
    }

    public static User user(Long id, String role) {
        User u = new User();
        u.setId(id);
        u.setEmail("user" + id + "@test.local");
        u.setDisplayName("User " + id);
        u.setRole(role);
        u.setEnabled(true);
        u.setCreatedAt(LocalDateTime.of(2026, 1, 1, 12, 0));
        u.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 12, 0));
        return u;
    }

    /** Yayınlanabilir video: hem posteri hem fragmanı var. */
    public static Video video(Long id, String title) {
        Video v = new Video();
        v.setId(id);
        v.setTitle(title);
        v.setGenre("Action");
        v.setRating(8.0);
        v.setReleaseDate(LocalDate.of(2020, 1, 1));
        v.setPosterPath("/poster" + id + ".jpg");
        v.setYoutubeTrailerId("trailer" + id);
        v.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return v;
    }

    /** Posteri olmayan video: liste uçlarından elenmesi beklenir. */
    public static Video videoWithoutPoster(Long id, String title) {
        Video v = video(id, title);
        v.setPosterPath(null);
        return v;
    }

    public static VideoRating rating(Long userId, Long videoId, int value) {
        VideoRating r = new VideoRating();
        r.setUserId(userId);
        r.setVideoId(videoId);
        r.setRating(value);
        r.setUpdatedAt(Instant.parse("2026-02-01T00:00:00Z"));
        return r;
    }

    public static VideoLike like(Long userId, Long videoId) {
        VideoLike l = new VideoLike();
        l.setUserId(userId);
        l.setVideoId(videoId);
        l.setCreatedAt(Instant.parse("2026-02-01T00:00:00Z"));
        return l;
    }

    public static VideoProgress progress(Long userId, Long videoId, long positionSeconds) {
        VideoProgress p = new VideoProgress();
        p.setUserId(userId);
        p.setVideoId(videoId);
        p.setPositionSeconds(positionSeconds);
        p.setDurationSeconds(7200L);
        p.setUpdatedAt(Instant.parse("2026-02-01T00:00:00Z"));
        return p;
    }

    public static WatchlistItem watchlistItem(Long userId, Long videoId) {
        WatchlistItem w = new WatchlistItem();
        w.setUserId(userId);
        w.setVideoId(videoId);
        w.setCreatedAt(Instant.parse("2026-02-01T00:00:00Z"));
        return w;
    }

    public static WatchHistory watchHistory(Long userId, Long videoId) {
        WatchHistory h = new WatchHistory();
        h.setUserId(userId);
        h.setVideoId(videoId);
        h.setWatchedAt(Instant.parse("2026-02-01T00:00:00Z"));
        return h;
    }

    public static VideoComment comment(Long id, Long userId, Long videoId, String text) {
        VideoComment c = new VideoComment();
        c.setId(id);
        c.setUserId(userId);
        c.setVideoId(videoId);
        c.setComment(text);
        c.setIsEdited(false);
        c.setCreatedAt(LocalDateTime.of(2026, 2, 1, 12, 0));
        return c;
    }

    /** Okunmamış, hiçbir tarafça silinmemiş mesaj. */
    public static Message message(Long id, Long senderId, Long receiverId, String content, LocalDateTime createdAt) {
        Message m = new Message();
        m.setId(id);
        m.setSenderId(senderId);
        m.setReceiverId(receiverId);
        m.setContent(content);
        m.setCreatedAt(createdAt);
        m.setIsRead(false);
        m.setIsDeletedBySender(false);
        m.setIsDeletedByReceiver(false);
        return m;
    }

    public static UserBlock block(Long blockerId, Long blockedId) {
        UserBlock b = new UserBlock();
        b.setBlockerId(blockerId);
        b.setBlockedId(blockedId);
        b.setCreatedAt(LocalDateTime.of(2026, 2, 1, 12, 0));
        return b;
    }

    public static Report report(Long id, Long reporterId, String type, Long targetId, String status) {
        Report r = new Report();
        r.setId(id);
        r.setReporterId(reporterId);
        r.setReporterEmail("user" + reporterId + "@test.local");
        r.setType(type);
        r.setTargetId(targetId);
        r.setTargetPreview("onizleme");
        r.setMessage("şikayet metni");
        r.setStatus(status);
        r.setCreatedAt(LocalDateTime.of(2026, 2, 1, 12, 0));
        return r;
    }

    public static VideoComment reply(Long id, Long userId, Long videoId, Long parentId, String text) {
        VideoComment c = comment(id, userId, videoId, text);
        c.setParentId(parentId);
        return c;
    }
}
