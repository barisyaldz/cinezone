package com.justwatch.api.repository;

import com.justwatch.api.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;


@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PerformanceQueriesTest {

    @Autowired private TestEntityManager em;

    @Autowired private VideoRepository videoRepository;
    @Autowired private VideoRatingRepository videoRatingRepository;
    @Autowired private VideoLikeRepository videoLikeRepository;
    @Autowired private VideoProgressRepository videoProgressRepository;
    @Autowired private VideoCommentRepository videoCommentRepository;
    @Autowired private WatchlistRepository watchlistRepository;

    private static final long USER = 1L;
    private static final long OTHER_USER = 2L;

    // ------------------------------------------------------------ yardımcılar

    private Video video(String title, String genre) {
        Video v = new Video();
        v.setTitle(title);
        v.setGenre(genre);
        v.setRating(8.0);
        v.setReleaseDate(LocalDate.of(2020, 1, 1));
        v.setPosterPath("/p.jpg");
        v.setYoutubeTrailerId("t");
        return em.persistAndFlush(v);
    }

    private void rating(long userId, long videoId, int value, Instant updatedAt) {
        VideoRating r = new VideoRating();
        r.setUserId(userId);
        r.setVideoId(videoId);
        r.setRating(value);
        r.setUpdatedAt(updatedAt);
        em.persistAndFlush(r);
    }

    private void like(long userId, long videoId, Instant createdAt) {
        VideoLike l = new VideoLike();
        l.setUserId(userId);
        l.setVideoId(videoId);
        l.setCreatedAt(createdAt);
        em.persistAndFlush(l);
    }

    private void progress(long userId, long videoId, long seconds, Instant updatedAt) {
        VideoProgress p = new VideoProgress();
        p.setUserId(userId);
        p.setVideoId(videoId);
        p.setPositionSeconds(seconds);
        p.setDurationSeconds(7200L);
        p.setUpdatedAt(updatedAt);
        em.persistAndFlush(p);
    }

    private VideoComment comment(long userId, long videoId, Long parentId, String text) {
        VideoComment c = new VideoComment();
        c.setUserId(userId);
        c.setVideoId(videoId);
        c.setParentId(parentId);
        c.setComment(text);
        c.setIsEdited(false);
        c.setCreatedAt(LocalDateTime.of(2026, 2, 1, 12, 0));
        return em.persistAndFlush(c);
    }

    private static Instant at(int day) {
        return Instant.parse("2026-02-0" + day + "T00:00:00Z");
    }

    // -------------------------------------------------------- sayım sorguları

    @Test
    @DisplayName("countByUserId: puanlar satır çekmeden sayılır ve kullanıcıya göre filtrelenir")
    void countsRatingsPerUser() {
        Video v1 = video("A", "Action");
        Video v2 = video("B", "Drama");
        rating(USER, v1.getId(), 9, at(1));
        rating(USER, v2.getId(), 8, at(2));
        rating(OTHER_USER, v1.getId(), 7, at(3));

        assertThat(videoRatingRepository.countByUserId(USER)).isEqualTo(2);
        assertThat(videoRatingRepository.countByUserId(OTHER_USER)).isEqualTo(1);
        assertThat(videoRatingRepository.countByUserId(999L)).isZero();
    }

    @Test
    @DisplayName("countByUserId: beğeniler satır çekmeden sayılır")
    void countsLikesPerUser() {
        Video v1 = video("A", "Action");
        Video v2 = video("B", "Drama");
        like(USER, v1.getId(), at(1));
        like(USER, v2.getId(), at(2));
        like(OTHER_USER, v1.getId(), at(3));

        assertThat(videoLikeRepository.countByUserId(USER)).isEqualTo(2);
    }

    @Test
    @DisplayName("countByVideoId: video başına yorum sayısı")
    void countsCommentsPerVideo() {
        Video v = video("A", "Action");
        comment(USER, v.getId(), null, "bir");
        comment(OTHER_USER, v.getId(), null, "iki");

        assertThat(videoCommentRepository.countByVideoId(v.getId())).isEqualTo(2);
    }

    // --------------------------------------------------- limit ve sıralama

    @Test
    @DisplayName("son puanlar: en yeniden eskiye sıralanır ve limit sorguda uygulanır")
    void recentRatingsAreOrderedAndLimited() {
        Video v1 = video("A", "Action");
        Video v2 = video("B", "Drama");
        Video v3 = video("C", "Comedy");
        rating(USER, v1.getId(), 5, at(1));
        rating(USER, v2.getId(), 6, at(3));
        rating(USER, v3.getId(), 7, at(2));

        List<VideoRating> top2 = videoRatingRepository
                .findByUserIdOrderByUpdatedAtDesc(USER, PageRequest.of(0, 2));

        assertThat(top2).hasSize(2);
        assertThat(top2).extracting(VideoRating::getVideoId)
                .containsExactly(v2.getId(), v3.getId());
    }

    @Test
    @DisplayName("beğeniler: sadece videoId kolonu döner, en yeniden eskiye")
    void likeVideoIdsAreProjectedAndOrdered() {
        Video v1 = video("A", "Action");
        Video v2 = video("B", "Drama");
        like(USER, v1.getId(), at(1));
        like(USER, v2.getId(), at(3));
        like(OTHER_USER, v1.getId(), at(2));

        List<Long> ids = videoLikeRepository.findVideoIdsByUserId(USER, PageRequest.of(0, 10));

        assertThat(ids).containsExactly(v2.getId(), v1.getId());
    }

    @Test
    @DisplayName("izlemeye devam et: en son güncellenen başta, limit sorguda")
    void continueWatchingIsOrderedAndLimited() {
        Video v1 = video("A", "Action");
        Video v2 = video("B", "Drama");
        progress(USER, v1.getId(), 100, at(1));
        progress(USER, v2.getId(), 200, at(3));

        List<VideoProgress> first = videoProgressRepository
                .findByUserIdOrderByUpdatedAtDesc(USER, PageRequest.of(0, 1));

        assertThat(first).hasSize(1);
        assertThat(first.get(0).getVideoId()).isEqualTo(v2.getId());
    }

    @Test
    @DisplayName("izleme listesi: en son eklenen başta, limit sorguda")
    void watchlistIsOrderedAndLimited() {
        Video v1 = video("A", "Action");
        Video v2 = video("B", "Drama");
        persistWatchlistItem(v1.getId(), at(1));
        persistWatchlistItem(v2.getId(), at(3));

        List<WatchlistItem> first = watchlistRepository
                .findByUserIdOrderByCreatedAtDesc(USER, PageRequest.of(0, 1));

        assertThat(first).hasSize(1);
        assertThat(first.get(0).getVideoId()).isEqualTo(v2.getId());
    }

    private void persistWatchlistItem(Long videoId, Instant createdAt) {
        WatchlistItem w = new WatchlistItem();
        w.setUserId(USER);
        w.setVideoId(videoId);
        w.setCreatedAt(createdAt);
        em.persistAndFlush(w);
    }

    // ------------------------------------------------------- toplama sorguları

    @Test
    @DisplayName("toplam izleme süresi DB'de toplanır")
    void sumsWatchSecondsInDatabase() {
        Video v1 = video("A", "Action");
        Video v2 = video("B", "Drama");
        progress(USER, v1.getId(), 1_200, at(1));
        progress(USER, v2.getId(), 800, at(2));
        progress(OTHER_USER, v1.getId(), 9_999, at(3));

        assertThat(videoProgressRepository.sumPositionSecondsByUserId(USER)).isEqualTo(2_000);
    }

    @Test
    @DisplayName("hiç kayıt yoksa toplam null değil 0 döner")
    void sumReturnsZeroInsteadOfNull() {
        assertThat(videoProgressRepository.sumPositionSecondsByUserId(999L)).isZero();
    }

    @Test
    @DisplayName("izlenen videoların id'leri tekrarsiz döner")
    void distinctVideoIdsFromProgress() {
        Video v1 = video("A", "Action");
        Video v2 = video("B", "Drama");
        progress(USER, v1.getId(), 10, at(1));
        progress(USER, v2.getId(), 20, at(2));

        assertThat(videoProgressRepository.findDistinctVideoIdsByUserId(USER))
                .containsExactlyInAnyOrder(v1.getId(), v2.getId());
    }

    @Test
    @DisplayName("tür projeksiyonu: sadece genre kolonu döner, boş/null türler elenir")
    void genreProjectionSkipsBlankValues() {
        Video withGenre = video("A", "Action, Drama");
        Video blankGenre = video("B", "   ");
        Video nullGenre = video("C", null);

        List<String> genres = videoRepository.findGenresByIdIn(
                List.of(withGenre.getId(), blankGenre.getId(), nullGenre.getId()));

        assertThat(genres).containsExactly("Action, Drama");
    }

    @Test
    @DisplayName("yanıt sayıları tek GROUP BY sorgusunda döner")
    void replyCountsComeBackGrouped() {
        Video v = video("A", "Action");
        VideoComment root1 = comment(USER, v.getId(), null, "kök 1");
        VideoComment root2 = comment(OTHER_USER, v.getId(), null, "kök 2");
        comment(OTHER_USER, v.getId(), root1.getId(), "yanıt 1");
        comment(USER, v.getId(), root1.getId(), "yanıt 2");

        Map<Long, Long> counts = toMap(videoCommentRepository
                .countRepliesByParentIdIn(List.of(root1.getId(), root2.getId())));

        assertThat(counts).containsEntry(root1.getId(), 2L);
        // Yanıtı olmayan kök yorum sonuçta hiç görünmez; çağıran tarafta 0 sayılır.
        assertThat(counts).doesNotContainKey(root2.getId());
    }

    private static Map<Long, Long> toMap(List<Object[]> rows) {
        Map<Long, Long> out = new HashMap<>();
        for (Object[] row : rows) {
            out.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return out;
    }
}
