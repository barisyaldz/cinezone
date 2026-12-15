package com.justwatch.api.repository;

import com.justwatch.api.model.Message;
import com.justwatch.api.model.UserBlock;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.VideoWatchTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Görev ilerlemesini ölçen sorgular gerçek bir veritabanında (H2, PostgreSQL modu). */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class QuestProgressQueriesTest {

    @Autowired private TestEntityManager em;
    @Autowired private VideoWatchTimeRepository watchTimeRepository;
    @Autowired private MessageRepository messageRepository;

    private static final long USER = 1L;

    private Video film(String genre, Integer minutes) {
        Video v = new Video();
        v.setTitle("Film " + genre + " " + minutes);
        v.setGenre(genre);
        v.setReleaseDate(LocalDate.of(2020, 1, 1));
        v.setDurationMinutes(minutes);
        return em.persistAndFlush(v);
    }

    private void watched(Video v, long seconds) {
        VideoWatchTime w = new VideoWatchTime(USER, v.getId());
        w.setWatchedSeconds(seconds);
        w.setUpdatedAt(Instant.now());
        em.persistAndFlush(w);
    }

    private void message(long from, long to) {
        Message m = new Message();
        m.setSenderId(from);
        m.setReceiverId(to);
        m.setContent("selam");
        em.persistAndFlush(m);
    }

    @Test
    @DisplayName("film süresinin %50'si izlenince sayılır, altında sayılmaz, süresiz film sayılmaz")
    void filmCountsAtHalfDuration() {
        watched(film("Drama", 100), 50 * 60);       // tam yarısı → sayılır
        watched(film("Drama", 100), 50 * 60 - 1);   // 1 sn eksik → sayılmaz
        watched(film("Horror", 120), 120 * 60);     // tamamı → sayılır
        watched(film("Horror", null), 5 * 3600);    // süresi bilinmiyor → sayılmaz

        assertThat(watchTimeRepository.countWatchedFilms(USER)).isEqualTo(2);
        assertThat(watchTimeRepository.countWatchedFilmsByGenre(USER, "Horror")).isEqualTo(1);
    }

    @Test
    @DisplayName("tür filtreli toplam süre yalnızca o türdeki filmleri toplar")
    void sumsByGenre() {
        watched(film("Horror, Thriller", 100), 3600);
        watched(film("Comedy", 100), 1800);

        assertThat(watchTimeRepository.sumWatchedSeconds(USER)).isEqualTo(5400);
        assertThat(watchTimeRepository.sumWatchedSecondsByGenre(USER, "horror")).isEqualTo(3600);
    }

    @Test
    @DisplayName("sohbet görevi: cevap vermeyen ve engelleyen kişiler sayılmaz")
    void countsOnlyMutualUnblockedConversations() {
        message(USER, 2L); message(2L, USER);   // karşılıklı → sayılır
        message(USER, 3L);                      // cevap yok (spam) → sayılmaz
        message(USER, 4L); message(4L, USER);   // karşılıklı ama engelledi → sayılmaz
        UserBlock block = new UserBlock();
        block.setBlockerId(4L);
        block.setBlockedId(USER);
        em.persistAndFlush(block);

        assertThat(messageRepository.countMutualConversationPartners(USER)).isEqualTo(1);
    }
}
