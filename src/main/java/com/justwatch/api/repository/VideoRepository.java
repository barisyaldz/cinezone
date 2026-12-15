package com.justwatch.api.repository;

import com.justwatch.api.model.Video;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface VideoRepository extends JpaRepository<Video, Long>, JpaSpecificationExecutor<Video> {


    List<Video> findByTitleContainingIgnoreCase(String title);

    List<Video> findByGenreIgnoreCase(String genre);

    Page<Video> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    Page<Video> findByGenreIgnoreCase(String genre, Pageable pageable);

    Page<Video> findByTitleContainingIgnoreCaseAndGenreIgnoreCase(String title, String genre, Pageable pageable);

    //dublicate kontrolü
    boolean existsByTmdbId(Long tmdbId);

    Video findByTmdbId(Long tmdbId);

    /** Medya ucu yalnızca bir filme kayıtlı dosyaları sunar (MediaStorage). */
    boolean existsByLocalVideoPath(String localVideoPath);

    // feedback

    boolean existsByTitleIgnoreCaseAndReleaseDate(String title, LocalDate releaseDate);

    Video findByTitleIgnoreCaseAndReleaseDate(String title, LocalDate releaseDate);


    @Query("select distinct v.genre from Video v where v.genre is not null and trim(v.genre) <> '' order by v.genre")
    List<String> findAllDistinctGenres();

    @Query("select v from Video v where lower(v.title) like lower(concat('%', :query, '%')) or lower(v.description) like lower(concat('%', :query, '%'))")
    Page<Video> searchByTitleOrDescription(@Param("query") String query, Pageable pageable);

    @Query("select v.title from Video v where lower(v.title) like lower(concat('%', :query, '%')) order by v.title")
    List<String> findTitleSuggestions(@Param("query") String query, Pageable pageable);

    @Query("select new com.justwatch.api.dto.VideoSuggestionDto(v.id, v.title, v.posterPath, v.localTitle, v.originalTitle) " +
           "from Video v where (lower(v.title) like lower(concat('%', :query, '%')) " +
           "or lower(v.localTitle) like lower(concat('%', :query, '%')) " +
           "or lower(v.originalTitle) like lower(concat('%', :query, '%'))) " +
           "and v.posterPath is not null and trim(v.posterPath) <> '' " +
           // En yüksek puanlı önce (puansızlar sona), eşitlikte ada göre.
           "order by v.rating desc nulls last, v.title")
    List<com.justwatch.api.dto.VideoSuggestionDto> findSuggestions(@Param("query") String query, Pageable pageable);

    @Query("select v from Video v where lower(v.genre) like lower(concat('%', :genre, '%'))")
    Page<Video> findByGenreContaining(@Param("genre") String genre, Pageable pageable);

    @org.springframework.data.jpa.repository.Modifying
    @Query("update Video v set v.genre = :next where v.genre = :current")
    int updateGenre(@Param("current") String current, @Param("next") String next);

    /** Yalnız adlar yazılır: eldeki nesneyi save() etmek o sırada yapılan bir düzenlemeyi ezerdi. */
    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Modifying
    @Query("update Video v set v.localTitle = :localTitle, v.originalTitle = :originalTitle where v.id = :id")
    int updateTitles(@Param("id") Long id, @Param("localTitle") String localTitle, @Param("originalTitle") String originalTitle);

    /** Satır: [tmdbId, id]. Katalogda zaten bulunan TMDB filmleri. */
    @Query("select v.tmdbId, v.id from Video v where v.tmdbId in :tmdbIds")
    List<Object[]> findIdsByTmdbIdIn(@Param("tmdbIds") java.util.Collection<Long> tmdbIds);

    // ── Öneri sorguları ──────────────────────────────────────────────────────
    // Rastgele seçim DB tarafında yapılır. Önceden tüm katalog belleğe alınıp
    // Java'da shuffle ediliyordu; katalog büyüdükçe doğrusal yavaşlıyordu.

    @Query("select v from Video v " +
           "where v.posterPath is not null and trim(v.posterPath) <> '' " +
           "and v.youtubeTrailerId is not null and trim(v.youtubeTrailerId) <> '' " +
           "and (:excludeId is null or v.id <> :excludeId) " +
           "order by function('random')")
    List<Video> findRandomPublishable(@Param("excludeId") Long excludeId, Pageable pageable);

    @Query("select v from Video v " +
           "where lower(v.genre) = lower(:genre) " +
           "and v.posterPath is not null and trim(v.posterPath) <> '' " +
           "and v.youtubeTrailerId is not null and trim(v.youtubeTrailerId) <> '' " +
           "and (:excludeId is null or v.id <> :excludeId) " +
           "order by function('random')")
    List<Video> findRandomByGenre(@Param("genre") String genre,
                                  @Param("excludeId") Long excludeId,
                                  Pageable pageable);

    // ── Projeksiyonlar ────────────────────────────────────────────────
    // Sadece tür bilgisi lazımsa Video entity'sini (açıklama, poster, backdrop...)
    // belleğe almaya gerek yok.

    @Query("select v.genre from Video v where v.id in :ids and v.genre is not null and trim(v.genre) <> ''")
    List<String> findGenresByIdIn(@Param("ids") java.util.Collection<Long> ids);

    // ── Data quality counts ──────────────────────────────────────────────────

    @Query("select count(v) from Video v where v.posterPath is null or trim(v.posterPath) = ''")
    long countMissingPoster();

    @Query("select count(v) from Video v where v.backdropPath is null or trim(v.backdropPath) = ''")
    long countMissingBackdrop();

    @Query("select count(v) from Video v where v.genre is null or trim(v.genre) = ''")
    long countMissingGenre();

    @Query("select count(v) from Video v where v.rating is null")
    long countMissingRating();

    @Query("select count(v) from Video v where v.youtubeTrailerId is null or trim(v.youtubeTrailerId) = ''")
    long countMissingTrailer();

    @Query("select count(v) from Video v where v.description is null or trim(v.description) = ''")
    long countMissingDescription();

    @Query("select count(v) from Video v where v.releaseDate is null")
    long countMissingReleaseDate();

    @Query("select count(v) from Video v " +
           "where (v.posterPath is not null and trim(v.posterPath) <> '') " +
           "and (v.genre is not null and trim(v.genre) <> '') " +
           "and v.rating is not null " +
           "and (v.youtubeTrailerId is not null and trim(v.youtubeTrailerId) <> '') " +
           "and (v.description is not null and trim(v.description) <> '') " +
           "and v.releaseDate is not null")
    long countFullyComplete();
}