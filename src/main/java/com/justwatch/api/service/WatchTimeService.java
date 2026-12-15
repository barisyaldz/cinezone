package com.justwatch.api.service;

import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.VideoWatchTime;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.repository.VideoWatchTimeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.OptionalLong;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gerçek izleme süresi sayacı. Oynatıcı, film ekranda oynarken geçen süreyi birkaç
 * saniyede bir "kalp atışı" olarak gönderir; burada kullanıcının hesabına eklenir.
 *
 * İstemciye körü körüne güvenilmez: bir kullanıcıya iki kredi arasında, aradan geçen
 * gerçek süreden fazlası yazılamaz (tüm filmler toplamında). Böylece
 *  - ileri sarma ve 2x hız süreyi artırmaz (zaten konum değil süre sayılır),
 *  - aynı anda iki sekmede film açmak süreyi ikiye katlamaz,
 *  - elle sahte istek atıp "5 saat izledim" demek işe yaramaz (istek başına en fazla
 *    {@link #MAX_SECONDS_PER_BEAT} sn ve o da geçen gerçek süreyle sınırlı),
 *  - aynı filmi tekrar tekrar izlemek süre kazandırmaz: bir filmden en fazla filmin
 *    kendi süresi kadar kazanılır (100 dk'lık filmden 100 dk). Süre dosyanın kendisinden
 *    okunur (VideoDurationService), tarayıcının bildirdiğine güvenilmez.
 */
@Service
public class WatchTimeService {

    /** Oynatıcı ~15 sn'de bir gönderir; arada kopma olursa bile tek istekte bundan fazlası yazılmaz. */
    static final long MAX_SECONDS_PER_BEAT = 60;
    /** Ağ gecikmesi payı. */
    static final long TOLERANCE_SECONDS = 1;

    private final VideoWatchTimeRepository watchTimeRepository;
    private final VideoRepository videoRepository;
    private final VideoDurationService videoDurationService;
    private final TransactionTemplate tx;
    private final Clock clock;
    /** Aynı kullanıcının eşzamanlı istekleri aynı "son kredi" değerini okuyup çift yazmasın. */
    private final ConcurrentHashMap<Long, Object> userLocks = new ConcurrentHashMap<>();

    @Autowired
    public WatchTimeService(VideoWatchTimeRepository watchTimeRepository,
                            VideoRepository videoRepository,
                            VideoDurationService videoDurationService,
                            PlatformTransactionManager transactionManager) {
        this(watchTimeRepository, videoRepository, videoDurationService,
                new TransactionTemplate(transactionManager), Clock.systemUTC());
    }

    WatchTimeService(VideoWatchTimeRepository watchTimeRepository,
                     VideoRepository videoRepository,
                     VideoDurationService videoDurationService,
                     TransactionTemplate tx,
                     Clock clock) {
        this.watchTimeRepository = watchTimeRepository;
        this.videoRepository = videoRepository;
        this.videoDurationService = videoDurationService;
        this.tx = tx;
        this.clock = clock;
    }

    /**
     * İstemcinin bildirdiği oynatma süresini, sunucu kurallarına göre kırparak ekler.
     * Kilit işlemin (commit dahil) dışında tutulur ki bir sonraki istek güncel değeri görsün.
     */
    public Credit credit(Long userId, Long videoId, long claimedSeconds) {
        long claimed = Math.max(0, Math.min(claimedSeconds, MAX_SECONDS_PER_BEAT));
        synchronized (userLocks.computeIfAbsent(userId, k -> new Object())) {
            return tx.execute(status -> {
                Video video = videoRepository.findById(videoId)
                        .orElseThrow(() -> new NotFoundException("Video bulunamadı."));
                Long duration = durationOf(video);
                Instant now = clock.instant();
                long allowed = claimed;
                Instant last = watchTimeRepository.findLastCreditAt(userId).orElse(null);
                if (last != null) {
                    long elapsed = Math.max(0, Duration.between(last, now).getSeconds()) + TOLERANCE_SECONDS;
                    allowed = Math.min(claimed, elapsed);
                }

                VideoWatchTime row = watchTimeRepository.findByUserIdAndVideoId(userId, videoId)
                        .orElseGet(() -> new VideoWatchTime(userId, videoId));
                if (duration != null) {
                    // Bu filmden kazanılabilecek süre doldu mu? Kalan kadarı yazılır.
                    allowed = Math.min(allowed, Math.max(0, duration - row.getWatchedSeconds()));
                }
                if (allowed > 0) {
                    row.setWatchedSeconds(row.getWatchedSeconds() + allowed);
                    row.setUpdatedAt(now);
                    row = watchTimeRepository.save(row);
                }
                return new Credit(allowed, row.getWatchedSeconds(), duration);
            });
        }
    }

    /** Oynatıcı açılınca: bu filmden şimdiye kadar kazanılan süre ve filmin süresi. */
    public Credit status(Long userId, Long videoId) {
        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new NotFoundException("Video bulunamadı."));
        long watched = watchTimeRepository.findByUserIdAndVideoId(userId, videoId)
                .map(VideoWatchTime::getWatchedSeconds).orElse(0L);
        return new Credit(0, watched, durationOf(video));
    }

    private Long durationOf(Video video) {
        OptionalLong d = videoDurationService.seconds(video);
        return d.isPresent() ? d.getAsLong() : null;
    }

    /**
     * credited: bu istekte yazılan saniye; totalSeconds: bu filmden kazanılan toplam süre;
     * durationSeconds: filmin süresi = bu filmden kazanılabilecek en fazla süre (bilinmiyorsa null).
     */
    public record Credit(long credited, long totalSeconds, Long durationSeconds) {}
}
