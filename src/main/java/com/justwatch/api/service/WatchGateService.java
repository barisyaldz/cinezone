package com.justwatch.api.service;

import com.justwatch.api.exception.ForbiddenException;
import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.VideoWatchTime;
import com.justwatch.api.repository.VideoCommentRepository;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.repository.VideoWatchTimeRepository;
import org.springframework.stereotype.Service;

import java.util.OptionalLong;

/**
 * "Filmi izlemeden yorum/beğeni/puan/öneri yok" kuralları.
 *
 * Ölçü, filmin konumu değil GERÇEK oynatma süresidir (VideoWatchTime, bkz. WatchTimeService):
 * ileri sarma ve 2x hız süre kazandırmaz, tekrar izleme bir filmden filmin süresinden fazla
 * kazandırmaz. Böylece 20. dakikaya atlayıp yorum yazmak işe yaramaz.
 *
 *  - Yorum, yanıt, beğeni ve puan: filmden en az {@link #MIN_INTERACT_SECONDS} (20 dk) izlenmiş
 *    olmalı. Film 20 dakikadan kısaysa filmin tamamı yeterlidir.
 *  - "Mutlaka İzlemelisin" listesine ekleme: filmin en az %{@link #MUST_WATCH_PERCENT}'i izlenmiş
 *    olmalı. Süresi bilinmeyen film eklenemez (yüzde hesaplanamaz).
 *
 * Kurallar yalnızca yeni işlemlere uygulanır; kural gelmeden önce yapılan yorum/beğeni/puanlar
 * silinmez. Beğeniyi geri almak, puanı görmek, listeden çıkarmak her zaman serbesttir.
 */
@Service
public class WatchGateService {

    public static final long MIN_INTERACT_SECONDS = 20 * 60;
    public static final int MUST_WATCH_PERCENT = 75;
    /** Bir kullanıcının bir filme yazabileceği en fazla ana yorum (yanıtlar hariç). */
    public static final int MAX_COMMENTS_PER_FILM = 2;

    private final VideoRepository videoRepository;
    private final VideoWatchTimeRepository watchTimeRepository;
    private final VideoDurationService videoDurationService;
    private final VideoCommentRepository videoCommentRepository;

    public WatchGateService(VideoRepository videoRepository,
                            VideoWatchTimeRepository watchTimeRepository,
                            VideoDurationService videoDurationService,
                            VideoCommentRepository videoCommentRepository) {
        this.videoRepository = videoRepository;
        this.watchTimeRepository = watchTimeRepository;
        this.videoDurationService = videoDurationService;
        this.videoCommentRepository = videoCommentRepository;
    }

    /** Film detay sayfası: hangi düğmeler açık, kilitliyse ne kadar kaldı. */
    public Status status(Long userId, Long videoId) {
        Video video = requireVideo(videoId);
        Long duration = durationOf(video);
        long watched = watchedSeconds(userId, videoId);
        long interactNeed = interactRequirement(duration);
        Long mustWatchNeed = mustWatchRequirement(duration);
        long myComments = videoCommentRepository.countByUserIdAndVideoIdAndParentIdIsNull(userId, videoId);
        return new Status(watched, duration,
                interactNeed, watched >= interactNeed,
                mustWatchNeed, mustWatchNeed != null && watched >= mustWatchNeed,
                myComments, MAX_COMMENTS_PER_FILM);
    }

    /**
     * Yorum/yanıt/beğeni/puan öncesi çağrılır.
     * @param action cümleye girecek eylem, örn. "Yorum yapmak", "Beğenmek"
     */
    public void requireInteraction(Long userId, Long videoId, String action) {
        Video video = requireVideo(videoId);
        long need = interactRequirement(durationOf(video));
        long watched = watchedSeconds(userId, videoId);
        if (watched < need) {
            throw new ForbiddenException(action + " için bu filmi en az " + minutes(need)
                    + " izlemelisin. Şu ana kadar " + minutes(watched) + " izledin."
                    + " İleri sarma ve hızlı oynatma süreye sayılmaz.");
        }
    }

    public void requireMustWatch(Long userId, Long videoId) {
        Video video = requireVideo(videoId);
        Long need = mustWatchRequirement(durationOf(video));
        if (need == null) {
            throw new ForbiddenException("Bu filmin süresi bilinmediği için \"Mutlaka İzlemelisin\" listesine eklenemez.");
        }
        long watched = watchedSeconds(userId, videoId);
        if (watched < need) {
            throw new ForbiddenException("\"Mutlaka İzlemelisin\" listesine eklemek için filmin en az %"
                    + MUST_WATCH_PERCENT + "'ini (" + minutes(need) + ") izlemelisin. Şu ana kadar "
                    + minutes(watched) + " izledin.");
        }
    }

    // ------------------------------------------------------------ yardımcılar

    static long interactRequirement(Long durationSeconds) {
        return durationSeconds != null && durationSeconds > 0
                ? Math.min(MIN_INTERACT_SECONDS, durationSeconds)
                : MIN_INTERACT_SECONDS;
    }

    /** Filmin %75'i (yukarı yuvarlanır); süre bilinmiyorsa null. */
    static Long mustWatchRequirement(Long durationSeconds) {
        if (durationSeconds == null || durationSeconds <= 0) return null;
        return (durationSeconds * MUST_WATCH_PERCENT + 99) / 100;
    }

    /** "20 dk", "1 sa 42 dk"; bir dakikadan azsa "0 dk". */
    static String minutes(long seconds) {
        long m = seconds / 60;
        if (m < 60) return m + " dk";
        return (m / 60) + " sa " + (m % 60) + " dk";
    }

    private long watchedSeconds(Long userId, Long videoId) {
        return watchTimeRepository.findByUserIdAndVideoId(userId, videoId)
                .map(VideoWatchTime::getWatchedSeconds).orElse(0L);
    }

    private Video requireVideo(Long videoId) {
        if (videoId == null) throw new IllegalArgumentException("Film bilgisi eksik.");
        return videoRepository.findById(videoId).orElseThrow(() -> new NotFoundException("Film bulunamadı."));
    }

    private Long durationOf(Video video) {
        OptionalLong d = videoDurationService.seconds(video);
        return d.isPresent() ? d.getAsLong() : null;
    }

    /**
     * watchedSeconds: bu filmin gerçek izlenme süresi; interactRequiredSeconds: yorum/beğeni/puan
     * için gereken süre; mustWatchRequiredSeconds: listeye ekleme için gereken süre (süre
     * bilinmiyorsa null); myCommentCount / maxComments: bu filme yazılan ana yorum sayısı ve sınırı.
     */
    public record Status(long watchedSeconds, Long durationSeconds,
                         long interactRequiredSeconds, boolean canInteract,
                         Long mustWatchRequiredSeconds, boolean canMustWatch,
                         long myCommentCount, int maxComments) {}
}
