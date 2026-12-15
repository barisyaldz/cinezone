package com.justwatch.api.service;

import com.justwatch.api.model.*;
import com.justwatch.api.support.Fixtures;
import jakarta.persistence.metamodel.EntityType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Hesap silme gerçek tablolarda (H2): kişisel kayıtlar gider, başkalarınınki kalır. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({AccountDeletionService.class, CommentRemovalService.class})
class AccountDeletionServiceTest {

    @Autowired private TestEntityManager em;
    @Autowired private AccountDeletionService service;

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 2, 1, 10, 0);
    private User leaving;
    private User staying;

    @BeforeEach
    void users() {
        leaving = em.persist(newUser("giden@test.local"));
        staying = em.persist(newUser("kalan@test.local"));
    }

    private static User newUser(String email) {
        User u = Fixtures.user(null, "USER");
        u.setEmail(email);
        u.setPassword("hash");
        return u;
    }

    private long count(String entity) {
        return em.getEntityManager().createQuery("select count(e) from " + entity + " e", Long.class).getSingleResult();
    }

    private void delete() {
        em.flush();
        em.clear();
        service.delete(em.find(User.class, leaving.getId()));
        em.flush();
        em.clear();
    }

    @Test
    @DisplayName("e-postayla kayıt olmuş kullanıcı silinebilir (token tablolarındaki yabancı anahtar engel olmaz)")
    void userWithVerificationTokensCanBeDeleted() {
        EmailVerificationToken token = new EmailVerificationToken();
        ReflectionTestUtils.setField(token, "token", "abc");
        ReflectionTestUtils.setField(token, "user", leaving);
        ReflectionTestUtils.setField(token, "expiresAt", NOW);
        ReflectionTestUtils.setField(token, "createdAt", NOW);
        em.persist(token);

        delete();

        assertThat(count("EmailVerificationToken")).isZero();
        assertThat(em.find(User.class, leaving.getId())).isNull();
        assertThat(em.find(User.class, staying.getId())).isNotNull();
    }

    @Test
    @DisplayName("iki yöndeki mesajlar ve engeller silinir, başkalarının sohbeti durur")
    void messagesAreDeletedInBothDirections() {
        em.persist(Fixtures.message(null, leaving.getId(), staying.getId(), "giden", NOW));
        em.persist(Fixtures.message(null, staying.getId(), leaving.getId(), "gelen", NOW));
        em.persist(Fixtures.message(null, staying.getId(), 999L, "başkası", NOW));
        em.persist(Fixtures.block(staying.getId(), leaving.getId()));

        delete();

        assertThat(count("Message")).isEqualTo(1);
        assertThat(count("UserBlock")).isZero();
    }

    @Test
    @DisplayName("yorumu, altındaki yanıtlar ve beğenilerle gider; başkasının yorumuna yazdığı yanıt da gider")
    void commentsGoWithRepliesAndLikes() {
        VideoComment mine = em.persist(Fixtures.comment(null, leaving.getId(), 1L, "yorumum"));
        VideoComment replyToMe = em.persist(Fixtures.reply(null, staying.getId(), 1L, mine.getId(), "yanıt"));
        VideoComment theirs = em.persist(Fixtures.comment(null, staying.getId(), 1L, "onun yorumu"));
        em.persist(Fixtures.reply(null, leaving.getId(), 1L, theirs.getId(), "benim yanıtım"));
        for (VideoComment c : List.of(mine, replyToMe)) {
            CommentLike like = new CommentLike();
            like.setUserId(staying.getId());
            like.setCommentId(c.getId());
            em.persist(like);
        }

        delete();

        assertThat(count("CommentLike")).isZero();
        assertThat(em.getEntityManager().createQuery("select c.id from VideoComment c", Long.class).getResultList())
                .containsExactly(theirs.getId());
    }

    @Test
    @DisplayName("KORUMA: userId taşıyan her tablo silme listesinde; yeni tablo eklenip unutulursa bu test düşer")
    void everyTableWithAUserIdIsHandled() {
        Set<String> withUserId = em.getEntityManager().getMetamodel().getEntities().stream()
                .filter(e -> e.getAttributes().stream().anyMatch(a -> a.getName().equals("userId")))
                .map(EntityType::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        @SuppressWarnings("unchecked")
        List<String> owned = (List<String>) ReflectionTestUtils.getField(AccountDeletionService.class, "OWNED");

        Set<String> handled = new TreeSet<>(owned);
        handled.addAll(List.of("VideoComment", "SupportTicket")); // ayrı sorguyla silinir
        handled.add("UserSanction"); // bilerek kalır: denetim kaydı ve IP banı
        assertThat(handled).containsAll(withUserId);
    }
}
