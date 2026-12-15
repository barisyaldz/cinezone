package com.justwatch.api.service;

import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.*;
import com.justwatch.api.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Yönetici panelindeki kullanıcı sayfası: kullanıcının sitede yaptığı her şey (puan, beğeni, listeler,
 * izleme süresi, girişler, şikâyetler). Özel mesajların içeriği bilerek YOKTUR: bir mesaj yöneticiye
 * ancak alıcısı şikâyet ederse görünür (ReportService).
 */
@Service
public class AdminUserActivityService {

    private static final String POSTER_PREFIX = "https://image.tmdb.org/t/p/w92";
    private static final int MAX_SIZE = 50;

    private final UserRepository userRepository;
    private final VideoRepository videoRepository;
    private final VideoCommentRepository commentRepository;
    private final VideoRatingRepository ratingRepository;
    private final VideoLikeRepository likeRepository;
    private final WatchlistRepository watchlistRepository;
    private final MustWatchRepository mustWatchRepository;
    private final VideoWatchTimeRepository watchTimeRepository;
    private final WatchHistoryRepository watchHistoryRepository;
    private final LoginHistoryRepository loginHistoryRepository;
    private final ReportRepository reportRepository;

    public AdminUserActivityService(UserRepository userRepository, VideoRepository videoRepository,
                                    VideoCommentRepository commentRepository, VideoRatingRepository ratingRepository,
                                    VideoLikeRepository likeRepository, WatchlistRepository watchlistRepository,
                                    MustWatchRepository mustWatchRepository, VideoWatchTimeRepository watchTimeRepository,
                                    WatchHistoryRepository watchHistoryRepository,
                                    LoginHistoryRepository loginHistoryRepository, ReportRepository reportRepository) {
        this.userRepository = userRepository;
        this.videoRepository = videoRepository;
        this.commentRepository = commentRepository;
        this.ratingRepository = ratingRepository;
        this.likeRepository = likeRepository;
        this.watchlistRepository = watchlistRepository;
        this.mustWatchRepository = mustWatchRepository;
        this.watchTimeRepository = watchTimeRepository;
        this.watchHistoryRepository = watchHistoryRepository;
        this.loginHistoryRepository = loginHistoryRepository;
        this.reportRepository = reportRepository;
    }

    public Summary summary(Long userId) {
        requireUser(userId);
        return new Summary(commentRepository.countByUserId(userId), ratingRepository.countByUserId(userId),
                ratingRepository.findAverageRatingByUserId(userId).orElse(null), likeRepository.countByUserId(userId),
                watchlistRepository.countByUserId(userId), mustWatchRepository.countByUserId(userId),
                watchHistoryRepository.countByUserId(userId), watchTimeRepository.sumWatchedSeconds(userId),
                reportRepository.countByReporterId(userId), reportRepository.countByReportedUserId(userId));
    }

    public Page<FilmRow> ratings(Long userId, int page, int size) {
        requireUser(userId);
        return films(ratingRepository.findByUserId(userId, pageable(page, size, "updatedAt")), VideoRating::getVideoId,
                (r, v) -> row(r.getVideoId(), v, r.getRating(), null, r.getUpdatedAt()));
    }

    public Page<FilmRow> likes(Long userId, int page, int size) {
        requireUser(userId);
        return films(likeRepository.findByUserId(userId, pageable(page, size, "createdAt")), VideoLike::getVideoId,
                (l, v) -> row(l.getVideoId(), v, null, null, l.getCreatedAt()));
    }

    public Page<FilmRow> watchlist(Long userId, int page, int size) {
        requireUser(userId);
        return films(watchlistRepository.findByUserId(userId, pageable(page, size, "createdAt")), WatchlistItem::getVideoId,
                (w, v) -> row(w.getVideoId(), v, null, null, w.getCreatedAt()));
    }

    public Page<FilmRow> mustWatch(Long userId, int page, int size) {
        requireUser(userId);
        return films(mustWatchRepository.findByUserId(userId, pageable(page, size, "createdAt")), MustWatch::getVideoId,
                (m, v) -> row(m.getVideoId(), v, null, null, m.getCreatedAt()));
    }

    public Page<FilmRow> watchTime(Long userId, int page, int size) {
        requireUser(userId);
        return films(watchTimeRepository.findByUserId(userId, pageable(page, size, "updatedAt")), VideoWatchTime::getVideoId,
                (t, v) -> row(t.getVideoId(), v, null, t.getWatchedSeconds(), t.getUpdatedAt()));
    }

    public Page<LoginRow> logins(Long userId, int page, int size) {
        requireUser(userId);
        return loginHistoryRepository.findByUserId(userId, pageable(page, size, "createdAt"))
                .map(l -> new LoginRow(l.getId(), LoginNotificationService.describeDevice(l.getUserAgent()),
                        l.getLocation(), l.getIpAddress(), l.getCreatedAt()));
    }

    public Page<ReportRow> reports(Long userId, int page, int size) {
        requireUser(userId);
        return reportRepository.findInvolving(userId, PageRequest.of(Math.max(page, 0), clamp(size)))
                .map(r -> new ReportRow(r.getId(), userId.equals(r.getReporterId()), r.getType(), r.getTargetPreview(),
                        r.getLink(), r.getMessage(), r.getStatus(), r.getResponseMessage(), r.getCreatedAt()));
    }

    /** Sayfadaki filmler tek sorguyla yüklenir. */
    private <T> Page<FilmRow> films(Page<T> page, Function<T, Long> videoId, java.util.function.BiFunction<T, Video, FilmRow> mapper) {
        Set<Long> ids = page.getContent().stream().map(videoId).collect(Collectors.toSet());
        Map<Long, Video> videos = new HashMap<>();
        if (!ids.isEmpty()) videoRepository.findAllById(ids).forEach(v -> videos.put(v.getId(), v));
        return page.map(item -> mapper.apply(item, videos.get(videoId.apply(item))));
    }

    private static FilmRow row(Long videoId, Video v, Integer rating, Long seconds, Object at) {
        return new FilmRow(videoId, v == null ? "Silinmiş film" : v.getTitle(),
                v == null || v.getPosterPath() == null ? null : POSTER_PREFIX + v.getPosterPath(),
                v == null ? null : v.getDurationMinutes(), v != null, rating, seconds, at);
    }

    private static Pageable pageable(int page, int size, String sortBy) {
        return PageRequest.of(Math.max(page, 0), clamp(size), Sort.by(Sort.Direction.DESC, sortBy));
    }

    private static int clamp(int size) {
        return Math.min(Math.max(size, 1), MAX_SIZE);
    }

    private void requireUser(Long userId) {
        if (!userRepository.existsById(userId)) throw new NotFoundException("Kullanıcı bulunamadı.");
    }

    public record Summary(long comments, long ratings, Double averageRating, long likes, long watchlist, long mustWatch,
                          long watched, long watchedSeconds, long reportsMade, long reportsAbout) {}

    /** rating yalnız puanlarda, watchedSeconds yalnız izleme süresinde dolu. at: son değişiklik. */
    public record FilmRow(Long videoId, String title, String posterUrl, Integer durationMinutes, boolean exists,
                          Integer rating, Long watchedSeconds, Object at) {}

    public record LoginRow(Long id, String device, String location, String ipAddress, LocalDateTime at) {}

    /** made: true ise şikâyeti bu kullanıcı yaptı, false ise onun hakkında yapıldı. */
    public record ReportRow(Long id, boolean made, String type, String preview, String link, String message,
                            String status, String response, LocalDateTime at) {}
}
