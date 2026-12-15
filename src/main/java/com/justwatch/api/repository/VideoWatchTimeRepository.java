package com.justwatch.api.repository;

import com.justwatch.api.model.VideoWatchTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface VideoWatchTimeRepository extends JpaRepository<VideoWatchTime, Long> {

    org.springframework.data.domain.Page<VideoWatchTime> findByUserId(Long userId, org.springframework.data.domain.Pageable pageable);

    Optional<VideoWatchTime> findByUserIdAndVideoId(Long userId, Long videoId);

    /** Kullanıcının herhangi bir filme son kredi aldığı an (duvar saati kontrolü için). */
    @Query("select max(w.updatedAt) from VideoWatchTime w where w.userId = :userId")
    Optional<Instant> findLastCreditAt(@Param("userId") Long userId);

    /** Gerçek toplam izleme süresi (saniye). */
    @Query("select coalesce(sum(w.watchedSeconds), 0) from VideoWatchTime w where w.userId = :userId")
    long sumWatchedSeconds(@Param("userId") Long userId);

    /** Belirli türdeki filmlerin gerçek toplam izleme süresi (saniye). */
    @Query("select coalesce(sum(w.watchedSeconds), 0) from VideoWatchTime w, Video v " +
           "where w.videoId = v.id and w.userId = :userId and lower(v.genre) like lower(concat('%', :genre, '%'))")
    long sumWatchedSecondsByGenre(@Param("userId") Long userId, @Param("genre") String genre);

    /**
     * "İzlenmiş" sayılan film sayısı: süresinin en az %50'si gerçekten oynatılmış filmler
     * (100 dk'lık film için 50 dk). Açıp kapatmak sayılmaz. Süresi bilinmeyen film sayılmaz;
     * yerel dosyası olan filmlerde süre ilk izlemede dosyadan okunup kaydedilir.
     */
    @Query("select count(w) from VideoWatchTime w, Video v where w.videoId = v.id and w.userId = :userId " +
           "and v.durationMinutes is not null and w.watchedSeconds * 2 >= v.durationMinutes * 60")
    long countWatchedFilms(@Param("userId") Long userId);

    @Query("select count(w) from VideoWatchTime w, Video v where w.videoId = v.id and w.userId = :userId " +
           "and lower(v.genre) like lower(concat('%', :genre, '%')) " +
           "and v.durationMinutes is not null and w.watchedSeconds * 2 >= v.durationMinutes * 60")
    long countWatchedFilmsByGenre(@Param("userId") Long userId, @Param("genre") String genre);
}
