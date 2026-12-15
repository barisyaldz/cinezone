package com.justwatch.api.repository;

import com.justwatch.api.model.BannedIp;
import com.justwatch.api.model.Message;
import com.justwatch.api.model.SanctionType;
import com.justwatch.api.model.User;
import com.justwatch.api.model.UserSanction;
import com.justwatch.api.model.Video;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * GERÇEK PostgreSQL'e karşı çalışan entegrasyon testleri.
 *
 * Neden gerekli: birim/dilim testleri H2'yi "MODE=PostgreSQL" ile çalıştırır.
 * Bu bir TAKLITTIR. Aşağıdaki sorgular H2'de doğrulanamaz:
 *
 *  - MessageRepository.findLastMessagesPerConversation: NATIVE SQL. Postgres
 *    tablo/kolon adlarıyla (messages, sender_id, is_deleted_by_sender) yazılmış
 *    ve LEAST/GREATEST ile gruplanmış. Native SQL, JPQL gibi lehçeye göre
 *    çevrilmez; yanlışsa SADECE gerçek Postgres'te ortaya çıkar.
 *  - function('random'): Hibernate bunu lehçeye göre çevirir. Postgres'te
 *    random(), başka veritabanlarında başka bir ad. Yanlış çevrilirse
 *    "öneri" uçları tamamen çöker.
 *
 * Bu sınıf *IT ile bittiği için "mvn test" sırasında ÇALIŞMAZ; sadece
 * "mvn verify" aşamasında, Docker varken çalışır. Böylece günlük geliştirme
 * döngüsü hızlı ve Docker'siz kalır.
 */
@Testcontainers
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "spring.sql.init.mode=never"
})
class PostgresQueriesIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MessageRepository messageRepository;
    @Autowired private VideoRepository videoRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private UserSanctionRepository sanctionRepository;
    @Autowired private BannedIpRepository bannedIpRepository;

    @Nested
    @DisplayName("UserSanctionRepository - IP banı ve Yaptırımlar sayfası")
    class Sanctions {

        private final LocalDateTime now = LocalDateTime.of(2026, 10, 20, 12, 0);

        private Long user(String name) {
            User u = Fixtures.user(null, "USER");
            u.setEmail(name.toLowerCase() + "@test.local");
            u.setDisplayName(name);
            u.setPassword("hash");
            return userRepository.saveAndFlush(u).getId();
        }

        private UserSanction sanction(Long userId, SanctionType type, LocalDateTime expiresAt) {
            return sanctionRepository.saveAndFlush(new UserSanction(userId, type, "sebep", userId, now.minusDays(1), expiresAt));
        }

        @Test
        @DisplayName("IP banı: adres aktif banla eşleşir, ban kaldırılınca serbest kalır; hesabın kendisi de banlı sayılır")
        void ipBanFollowsSanction() {
            Long ali = user("Ali");
            UserSanction ban = sanction(ali, SanctionType.IP_BAN, null);
            bannedIpRepository.saveAndFlush(new BannedIp("1.2.3.4", ban.getId(), now));

            assertThat(sanctionRepository.isIpBanned("1.2.3.4")).isTrue();
            assertThat(sanctionRepository.isIpBanned("9.9.9.9")).isFalse();
            assertThat(sanctionRepository.isBanned(ali, now)).isTrue();
            assertThat(sanctionRepository.findBannedUserIds(List.of(ali), now)).containsExactly(ali);

            ban.revoke(ali, now);
            sanctionRepository.saveAndFlush(ban);

            assertThat(sanctionRepository.isIpBanned("1.2.3.4")).isFalse();
            assertThat(sanctionRepository.isBanned(ali, now)).isFalse();
        }

        @Test
        @DisplayName("arama: tür, aktiflik ve ad/e-posta filtresi birlikte çalışır")
        void searchFilters() {
            Long ayse = user("Ayşe");
            Long mehmet = user("Mehmet");
            sanction(ayse, SanctionType.BAN, null);
            sanction(mehmet, SanctionType.BAN, now.minusHours(1));      // süresi dolmuş
            sanction(mehmet, SanctionType.TIMEOUT, now.plusHours(1));
            var all = List.of("BAN", "IP_BAN", "TIMEOUT");
            var page = PageRequest.of(0, 10);

            assertThat(sanctionRepository.search(List.of("BAN", "IP_BAN"), true, "", now, page).getContent())
                    .extracting(UserSanction::getUserId).containsExactly(ayse);
            assertThat(sanctionRepository.search(all, false, "", now, page).getTotalElements()).isEqualTo(3);
            assertThat(sanctionRepository.search(all, false, "mehmet", now, page).getContent())
                    .extracting(UserSanction::getUserId).containsOnly(mehmet);
        }
    }

    @Nested
    @DisplayName("MessageRepository - NATIVE SQL")
    class NativeConversationQuery {

        private Message send(long senderId, long receiverId, String content, LocalDateTime at) {
            Message m = Fixtures.message(null, senderId, receiverId, content, at);
            return messageRepository.saveAndFlush(m);
        }

        @Test
        @DisplayName("native sorgu gerçek Postgres'te çalışır ve sohbet başına TEK satır döner")
        void returnsOneRowPerConversation() {
            send(7L, 99L, "birinci", LocalDateTime.of(2026, 2, 1, 10, 0));
            send(99L, 7L, "ikinci", LocalDateTime.of(2026, 2, 1, 11, 0));
            send(7L, 99L, "ucuncu", LocalDateTime.of(2026, 2, 1, 12, 0));
            send(7L, 55L, "başka sohbet", LocalDateTime.of(2026, 2, 1, 9, 0));

            List<Message> last = messageRepository.findLastMessagesPerConversation(7L);

            // 99 ile olan sohbetten 1, 55 ile olan sohbetten 1 satır.
            assertThat(last).hasSize(2);
            assertThat(last).extracting(Message::getContent)
                    .containsExactlyInAnyOrder("ucuncu", "başka sohbet");
        }

        @Test
        @DisplayName("LEAST/GREATEST gruplaması yönden bağımsızdır: A->B ve B->A aynı sohbettir")
        void groupingIsDirectionIndependent() {
            send(7L, 99L, "ben yazdım", LocalDateTime.of(2026, 2, 1, 10, 0));
            send(99L, 7L, "o yazdı", LocalDateTime.of(2026, 2, 1, 11, 0));

            assertThat(messageRepository.findLastMessagesPerConversation(7L)).hasSize(1);
        }

        @Test
        @DisplayName("gönderen tarafından silinen mesaj gönderenin listesinde görünmez")
        void senderDeletedMessagesAreHiddenFromSender() {
            Message m = send(7L, 99L, "silinecek", LocalDateTime.of(2026, 2, 1, 10, 0));
            m.setIsDeletedBySender(true);
            messageRepository.saveAndFlush(m);

            assertThat(messageRepository.findLastMessagesPerConversation(7L)).isEmpty();
            // Karşı taraf için hâlâ görünür olmalı.
            assertThat(messageRepository.findLastMessagesPerConversation(99L)).hasSize(1);
        }

        @Test
        @DisplayName("sonuçlar en yeni sohbet başta olacak şekilde sıralanır")
        void conversationsAreOrderedNewestFirst() {
            send(7L, 55L, "eski", LocalDateTime.of(2026, 2, 1, 9, 0));
            send(7L, 99L, "yeni", LocalDateTime.of(2026, 2, 1, 12, 0));

            assertThat(messageRepository.findLastMessagesPerConversation(7L))
                    .extracting(Message::getContent)
                    .containsExactly("yeni", "eski");
        }

        @Test
        @DisplayName("hiç mesajı olmayan kullanıcı için boş liste döner")
        void noMessagesYieldsEmptyList() {
            assertThat(messageRepository.findLastMessagesPerConversation(1234L)).isEmpty();
        }

        @Test
        @DisplayName("okunmamış sayımı gönderene göre gruplanır")
        void unreadCountsAreGroupedBySender() {
            send(99L, 7L, "bir", LocalDateTime.of(2026, 2, 1, 10, 0));
            send(99L, 7L, "iki", LocalDateTime.of(2026, 2, 1, 11, 0));
            send(55L, 7L, "uc", LocalDateTime.of(2026, 2, 1, 12, 0));

            List<Object[]> rows = messageRepository.countUnreadPerSender(7L);

            assertThat(rows).hasSize(2);
            assertThat(rows).anySatisfy(r -> {
                assertThat(r[0]).isEqualTo(99L);
                assertThat(r[1]).isEqualTo(2L);
            });
        }
    }

    @Nested
    @DisplayName("VideoRepository - function('random') lehçe çevirisi")
    class RandomOrdering {

        @BeforeEach
        void seedCatalog() {
            for (long i = 1; i <= 8; i++) {
                Video v = new Video();
                v.setTitle("Film " + i);
                v.setGenre(i % 2 == 0 ? "Action" : "Drama");
                v.setPosterPath("/poster" + i + ".jpg");
                v.setYoutubeTrailerId("trailer" + i);
                v.setReleaseDate(LocalDate.of(2020, 1, 1));
                v.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
                videoRepository.saveAndFlush(v);
            }
        }

        @Test
        @DisplayName("random() Postgres lehçesine doğru çevrilir ve limit uygulanır")
        void randomOrderingWorksOnPostgres() {
            List<Video> picked = videoRepository.findRandomPublishable(null, PageRequest.of(0, 3));

            assertThat(picked).hasSize(3);
        }

        @Test
        @DisplayName("dışlanan film rastgele seçime dahil edilmez")
        void excludedVideoIsNeverReturned() {
            Long excluded = videoRepository.findAll().get(0).getId();

            List<Video> picked = videoRepository.findRandomPublishable(excluded, PageRequest.of(0, 8));

            assertThat(picked).extracting(Video::getId).doesNotContain(excluded);
        }

        @Test
        @DisplayName("tür bazlı rastgele seçim sadece o türden film döndürür")
        void genreFilterIsApplied() {
            List<Video> picked = videoRepository.findRandomByGenre("action", null, PageRequest.of(0, 10));

            assertThat(picked).isNotEmpty();
            assertThat(picked).extracting(Video::getGenre).containsOnly("Action");
        }

        @Test
        @DisplayName("posteri veya fragmanı olmayan film rastgele seçime girmez")
        void unpublishableVideosAreExcluded() {
            Video broken = new Video();
            broken.setTitle("Postersiz");
            broken.setGenre("Drama");
            broken.setPosterPath("   ");
            broken.setYoutubeTrailerId("trailer-x");
            broken.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
            videoRepository.saveAndFlush(broken);

            List<Video> picked = videoRepository.findRandomPublishable(null, PageRequest.of(0, 50));

            assertThat(picked).extracting(Video::getTitle).doesNotContain("Postersiz");
        }
    }

    @Nested
    @DisplayName("Postgres'e özgü davranışlar")
    class PostgresSpecifics {

        @Test
        @DisplayName("lower(...) like arama Postgres'te de büyük/küçük harf duyarsızdır")
        void caseInsensitiveSearchWorks() {
            Video v = new Video();
            v.setTitle("The MATRIX");
            v.setGenre("Science Fiction, Action");
            v.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
            videoRepository.saveAndFlush(v);

            assertThat(videoRepository.findByGenreContaining("action", PageRequest.of(0, 10)))
                    .isNotEmpty();
        }

        @Test
        @DisplayName("tür metnini toplu değiştirme gerçek Postgres'te çalışır")
        void genreUpdateWorks() {
            Video v = new Video();
            v.setTitle("Film");
            v.setGenre("Bilim Kurgu, Aksiyon");
            v.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
            videoRepository.saveAndFlush(v);

            int updated = videoRepository.updateGenre("Bilim Kurgu, Aksiyon", "Bilim Kurgu, Action");

            assertThat(updated).isEqualTo(1);
        }
    }
}
