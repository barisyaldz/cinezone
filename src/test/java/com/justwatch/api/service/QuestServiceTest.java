package com.justwatch.api.service;

import com.justwatch.api.dto.QuestDto;
import com.justwatch.api.dto.TagDto;
import com.justwatch.api.model.Quest;
import com.justwatch.api.model.QuestBaseline;
import com.justwatch.api.model.QuestLevel;
import com.justwatch.api.model.QuestType;
import com.justwatch.api.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuestServiceTest {

    @Mock private QuestRepository questRepository;
    @Mock private QuestLevelRepository questLevelRepository;
    @Mock private QuestBaselineRepository questBaselineRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;
    @Mock private TagService tagService;
    @Mock private VideoRepository videoRepository;
    @Mock private VideoCommentRepository videoCommentRepository;
    @Mock private VideoWatchTimeRepository videoWatchTimeRepository;
    @Mock private VideoRatingRepository videoRatingRepository;
    @Mock private VideoLikeRepository videoLikeRepository;
    @Mock private MustWatchRepository mustWatchRepository;
    @Mock private MessageRepository messageRepository;
    @Mock private AuditService auditService;
    @InjectMocks private QuestService questService;

    private Quest quest(Long id, QuestType type, int lastTarget) {
        Quest q = new Quest();
        q.setId(id);
        q.setTitle("Görev " + id);
        q.setType(type);
        q.setTarget(lastTarget);
        q.setActive(true);
        return q;
    }

    private static TagDto tag(Long id, String name) {
        return new TagDto(id, name, null, "🎬", null, "#10b981", null, null, null);
    }

    private void givenQuests(List<Quest> quests, List<QuestLevel> levels) {
        when(questRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(quests);
        when(questLevelRepository.findByQuestIdInOrderByQuestIdAscLevelNoAsc(any())).thenReturn(levels);
    }

    private static QuestService.LevelInput level(int target) {
        return new QuestService.LevelInput(target, null, null);
    }

    @Test
    @DisplayName("ilerleme üzerinde çalışılan seviyenin hedefinde kırpılır; aynı ölçü bir kez sayılır")
    void progressIsCappedAndCountedOnce() {
        givenQuests(List.of(quest(1L, QuestType.COMMENT_COUNT, 20), quest(2L, QuestType.COMMENT_COUNT, 5)),
                List.of(new QuestLevel(1L, 1, 20, null), new QuestLevel(2L, 1, 5, null)));
        when(videoCommentRepository.countQuestComments(7L)).thenReturn(12L);

        List<QuestDto> result = questService.questsForUser(7L);

        assertThat(result.get(0).progress()).isEqualTo(12L);
        assertThat(result.get(0).completed()).isFalse();
        assertThat(result.get(1).progress()).isEqualTo(5L);
        assertThat(result.get(1).completed()).isTrue();
        verify(videoCommentRepository, times(1)).countQuestComments(7L);
    }

    @Test
    @DisplayName("seviyeli görev: 10. saat bitince sıradaki seviye 10/50 olarak görünür")
    void levelledQuestShowsNextLevel() {
        Quest q = quest(1L, QuestType.WATCH_HOURS, 250);
        givenQuests(List.of(q), List.of(
                new QuestLevel(1L, 1, 10, 1L), new QuestLevel(1L, 2, 50, 2L),
                new QuestLevel(1L, 3, 100, 3L), new QuestLevel(1L, 4, 250, 4L)));
        when(videoWatchTimeRepository.sumWatchedSeconds(7L)).thenReturn(10 * 3600L);

        QuestDto dto = questService.questsForUser(7L).get(0);

        assertThat(dto.currentLevel()).isEqualTo(2);
        assertThat(dto.progress()).isEqualTo(10L);
        assertThat(dto.target()).isEqualTo(50);
        assertThat(dto.completed()).isFalse();
        assertThat(dto.levels()).extracting(QuestDto.Level::completed).containsExactly(true, false, false, false);
        verify(tagService).awardForQuest(7L, 1L, "Görev 1 (Seviye 1)");
        verify(tagService, never()).awardForQuest(eq(7L), eq(2L), anyString());
    }

    @Test
    @DisplayName("birden çok seviyeyi aşan kullanıcı tüm ulaştığı unvanları alır")
    void reachingSeveralLevelsAwardsEachTag() {
        Quest q = quest(1L, QuestType.WATCH_HOURS, 250);
        givenQuests(List.of(q), List.of(
                new QuestLevel(1L, 1, 10, 1L), new QuestLevel(1L, 2, 50, 2L),
                new QuestLevel(1L, 3, 100, 3L), new QuestLevel(1L, 4, 250, 4L)));
        when(videoWatchTimeRepository.sumWatchedSeconds(7L)).thenReturn(300 * 3600L);

        QuestDto dto = questService.questsForUser(7L).get(0);

        assertThat(dto.completed()).isTrue();
        assertThat(dto.currentLevel()).isEqualTo(4);
        assertThat(dto.progress()).isEqualTo(250L);
        verify(tagService, times(4)).awardForQuest(eq(7L), anyLong(), anyString());
    }

    @Test
    @DisplayName("izleme süresi gerçek oynatma süresinden, saniyeden saate çevrilerek (tam saat) hesaplanır")
    void watchHoursAreWholeHours() {
        when(videoWatchTimeRepository.sumWatchedSeconds(7L)).thenReturn(3 * 3600L + 3599L);

        assertThat(questService.measure(QuestType.WATCH_HOURS, 7L)).isEqualTo(3L);
    }

    @Test
    @DisplayName("sohbet puanı: karşılıklı sohbette her 100 mesaj 1 puan (aşağı yuvarlanır)")
    void messagePointsAreHundredMessagesEach() {
        when(messageRepository.countMutualMessagesSent(7L)).thenReturn(1999L);

        assertThat(questService.measure(QuestType.MESSAGE_POINTS, 7L)).isEqualTo(19L);
        // Tür filtresi verilse bile sohbet puanı türe bağlı değildir.
        assertThat(questService.measure(QuestType.MESSAGE_POINTS, "Horror", 7L)).isEqualTo(19L);
    }

    @Test
    @DisplayName("Mutlaka İzlemelisin görevi o listeyi sayar, türe göre süzülebilir")
    void mustWatchCountUsesMustWatchList() {
        when(mustWatchRepository.countByUserId(7L)).thenReturn(4L);
        when(mustWatchRepository.countByUserIdAndGenre(7L, "Horror")).thenReturn(1L);

        assertThat(questService.measure(QuestType.MUST_WATCH_COUNT, 7L)).isEqualTo(4L);
        assertThat(questService.measure(QuestType.MUST_WATCH_COUNT, "Horror", 7L)).isEqualTo(1L);
    }

    @Test
    @DisplayName("film sayısı görevi açıp kapatılan filmleri değil gerçekten izlenenleri sayar")
    void filmsWatchedUsesRealWatchThreshold() {
        when(videoWatchTimeRepository.countWatchedFilms(7L)).thenReturn(2L);

        assertThat(questService.measure(QuestType.FILMS_WATCHED, 7L)).isEqualTo(2L);
    }

    @Test
    @DisplayName("tür filtreli görev yalnızca o türdeki filmleri sayar")
    void genreFilteredQuestUsesGenreQuery() {
        Quest q = quest(1L, QuestType.WATCH_HOURS, 100);
        q.setGenre("Horror");
        givenQuests(List.of(q), List.of(new QuestLevel(1L, 1, 100, null)));
        when(videoWatchTimeRepository.sumWatchedSecondsByGenre(7L, "Horror")).thenReturn(40 * 3600L);

        QuestDto dto = questService.questsForUser(7L).get(0);

        assertThat(dto.progress()).isEqualTo(40L);
        assertThat(dto.genreLabel()).isEqualTo("Korku");
        verify(videoWatchTimeRepository, never()).sumWatchedSeconds(any());
    }

    @Test
    @DisplayName("sohbet görevi yalnızca karşılıklı sohbetleri sayar, tür filtresi yok sayılır")
    void messageQuestCountsMutualConversationsOnly() {
        when(messageRepository.countMutualConversationPartners(7L)).thenReturn(4L);

        assertThat(questService.measure(QuestType.MESSAGE_PARTNERS, "Horror", 7L)).isEqualTo(4L);
    }

    @Test
    @DisplayName("yeni görev tüm aktif kullanıcılara tek seferde duyurulur")
    void createNotifiesAllUsers() {
        when(questRepository.save(any())).thenAnswer(inv -> {
            Quest q = inv.getArgument(0);
            q.setId(9L);
            return q;
        });
        when(questLevelRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findEnabledIds()).thenReturn(List.of(1L, 2L, 3L));

        questService.create(1L, new QuestService.QuestInput("20 yorum yap", null, QuestType.COMMENT_COUNT, null,
                List.of(level(20))));

        verify(notificationService).createForUsers(eq(List.of(1L, 2L, 3L)), eq("NEW_QUEST"),
                contains("20 yorum yap"), anyString(), eq(9L), eq("/quests"));
    }

    @Test
    @DisplayName("pasif eklenen görev ilk aktifleştirmede bir kez duyurulur, sonrakilerde duyurulmaz")
    void passiveQuestIsAnnouncedOnFirstActivationOnly() {
        Quest q = quest(5L, QuestType.LIKE_COUNT, 100);
        q.setActive(false);
        when(questRepository.findById(5L)).thenReturn(Optional.of(q));
        when(questRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(questLevelRepository.findByQuestIdOrderByLevelNoAsc(5L)).thenReturn(List.of(new QuestLevel(5L, 1, 100, null)));
        when(userRepository.findEnabledIds()).thenReturn(List.of(1L, 2L));

        questService.setActive(5L, true);
        questService.setActive(5L, false);
        questService.setActive(5L, true);

        verify(notificationService, times(1)).createForUsers(eq(List.of(1L, 2L)), eq("NEW_QUEST"),
                contains("Görev 5"), anyString(), eq(5L), eq("/quests"));
        assertThat(q.getAnnouncedAt()).isNotNull();
    }

    @Test
    @DisplayName("yeni görevde ilerleme oluşturulduğu andan başlar: önceki aktivite sayılmaz, unvan verilmez")
    void createStartsProgressFromZero() {
        when(tagService.create(eq(1L), any())).thenReturn(tag(40L, "Ürkek"), tag(41L, "Korkusuz"));
        when(questRepository.save(any())).thenAnswer(inv -> {
            Quest q = inv.getArgument(0);
            q.setId(9L);
            return q;
        });
        List<QuestLevel> saved = new ArrayList<>();
        when(questLevelRepository.save(any())).thenAnswer(inv -> {
            saved.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(userRepository.findAllIds()).thenReturn(List.of(1L, 2L));
        when(videoWatchTimeRepository.sumWatchedSecondsByGenre(1L, "Horror")).thenReturn(120 * 3600L);
        when(videoWatchTimeRepository.sumWatchedSecondsByGenre(2L, "Horror")).thenReturn(20 * 3600L);

        questService.create(1L, new QuestService.QuestInput("Korku Yolu", null, QuestType.WATCH_HOURS, "Horror", List.of(
                new QuestService.LevelInput(10, null, new TagService.TagInput("Ürkek", null, "👻", null, "#94a3b8")),
                new QuestService.LevelInput(100, null, new TagService.TagInput("Korkusuz", null, "🩸", null, "#ef4444")))));

        assertThat(saved).extracting(QuestLevel::getRewardTagId).containsExactly(40L, 41L);
        assertThat(savedBaselines()).extracting(QuestBaseline::getUserId, QuestBaseline::getBaseline)
                .containsExactlyInAnyOrder(tuple(1L, 120L), tuple(2L, 20L));
        verify(tagService, never()).awardForQuest(anyLong(), anyLong(), anyString());
    }

    @SuppressWarnings("unchecked")
    private List<QuestBaseline> savedBaselines() {
        var captor = org.mockito.ArgumentCaptor.forClass(Iterable.class);
        verify(questBaselineRepository, atLeastOnce()).saveAll(captor.capture());
        List<QuestBaseline> out = new ArrayList<>();
        ((Iterable<QuestBaseline>) captor.getValue()).forEach(out::add);
        return out;
    }

    private static QuestBaseline baseline(Long questId, Long userId, long value, Long frozen) {
        QuestBaseline b = new QuestBaseline(questId, userId);
        b.setBaseline(value);
        b.setFrozenProgress(frozen);
        return b;
    }

    @Test
    @DisplayName("ilerleme baseline'dan itibaren sayılır: 30 yorumu olup baseline'ı 22 olan 8'de görünür")
    void progressIsCountedFromBaseline() {
        givenQuests(List.of(quest(1L, QuestType.COMMENT_COUNT, 20)), List.of(new QuestLevel(1L, 1, 20, null)));
        when(questBaselineRepository.findByUserIdAndQuestIdIn(eq(7L), any())).thenReturn(List.of(baseline(1L, 7L, 22, null)));
        when(videoCommentRepository.countQuestComments(7L)).thenReturn(30L);

        assertThat(questService.questsForUser(7L).get(0).progress()).isEqualTo(8L);
    }

    @Test
    @DisplayName("pasif görev ilk aktifleşince ilerleme o anki ölçüden başlar (0 görünür)")
    void firstActivationStartsFromCurrentMeasure() {
        Quest q = quest(5L, QuestType.LIKE_COUNT, 100);
        q.setActive(false);
        when(questRepository.findById(5L)).thenReturn(Optional.of(q));
        when(questRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(questLevelRepository.findByQuestIdOrderByLevelNoAsc(5L)).thenReturn(List.of(new QuestLevel(5L, 1, 100, null)));
        when(userRepository.findAllIds()).thenReturn(List.of(7L));
        when(videoLikeRepository.countByUserId(7L)).thenReturn(150L);

        questService.setActive(5L, true);

        assertThat(savedBaselines()).singleElement().satisfies(b -> {
            assertThat(b.getBaseline()).isEqualTo(150L);
            assertThat(b.getFrozenProgress()).isNull();
        });
    }

    @Test
    @DisplayName("pasife alınan görevde ilerleme donar; pasifken yapılanlar tekrar aktifleşince sayılmaz")
    void pausedQuestDoesNotProgress() {
        Quest q = quest(5L, QuestType.LIKE_COUNT, 100);
        when(questRepository.findById(5L)).thenReturn(Optional.of(q));
        when(questRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(questLevelRepository.findByQuestIdOrderByLevelNoAsc(5L)).thenReturn(List.of(new QuestLevel(5L, 1, 100, null)));
        when(userRepository.findAllIds()).thenReturn(List.of(7L));
        QuestBaseline row = baseline(5L, 7L, 10, null);
        when(questBaselineRepository.findByQuestId(5L)).thenReturn(List.of(row));
        // Aktifken 10 -> 25 beğeni (ilerleme 15), pasifken 25 -> 60.
        when(videoLikeRepository.countByUserId(7L)).thenReturn(25L, 60L);

        questService.setActive(5L, false);
        assertThat(row.getFrozenProgress()).isEqualTo(15L);

        questService.setActive(5L, true);
        assertThat(row.getBaseline()).isEqualTo(45L);   // 60 - 15: ilerleme 15'te kalır
        assertThat(row.getFrozenProgress()).isNull();
    }

    @Test
    @DisplayName("aynı duruma tekrar geçmek (aktif görevi aktifleştirmek) baseline'a dokunmaz")
    void settingSameStateKeepsBaseline() {
        Quest q = quest(5L, QuestType.LIKE_COUNT, 100);
        when(questRepository.findById(5L)).thenReturn(Optional.of(q));
        when(questRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(questLevelRepository.findByQuestIdOrderByLevelNoAsc(5L)).thenReturn(List.of(new QuestLevel(5L, 1, 100, null)));

        questService.setActive(5L, true);

        verify(questBaselineRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("görev türü değişirse ilerleme sıfırlanır")
    void changingTypeResetsProgress() {
        Quest q = quest(5L, QuestType.LIKE_COUNT, 10);
        when(questRepository.findById(5L)).thenReturn(Optional.of(q));
        when(questRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(questLevelRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findAllIds()).thenReturn(List.of(7L));
        when(videoCommentRepository.countQuestComments(7L)).thenReturn(33L);

        questService.update(1L, 5L, new QuestService.QuestInput("Yorumcu", null, QuestType.COMMENT_COUNT, null,
                List.of(level(10))));

        verify(questBaselineRepository).deleteByQuestId(5L);
        assertThat(savedBaselines()).singleElement().extracting(QuestBaseline::getBaseline).isEqualTo(33L);
    }

    @Test
    @DisplayName("seviye hedefleri artan sırada olmalı")
    void levelTargetsMustIncrease() {
        assertThatThrownBy(() -> questService.create(1L, new QuestService.QuestInput("Ters sıra", null,
                QuestType.LIKE_COUNT, null, List.of(level(50), level(10)))))
                .hasMessageContaining("2. seviyenin hedefi bir önceki seviyeden büyük");
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("hedefsiz görev oluşturulamaz")
    void targetIsRequired() {
        assertThatThrownBy(() -> questService.create(1L,
                new QuestService.QuestInput("Boş hedef", null, QuestType.LIKE_COUNT, null, List.of(level(0)))))
                .hasMessageContaining("hedefi");
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("ödül unvanı silinmiş seviye ile görev kaydedilemez")
    void missingRewardTagIsRejected() {
        when(tagService.find(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> questService.create(1L, new QuestService.QuestInput("Unvanlı", null,
                QuestType.LIKE_COUNT, null, List.of(new QuestService.LevelInput(5, 99L, null)))))
                .hasMessageContaining("ödül unvanı bulunamadı");
    }

    @Test
    @DisplayName("hedef cümlesi tür ve miktarla okunur biçimde kurulur")
    void goalSentenceReadsNaturally() {
        Quest q = quest(1L, QuestType.WATCH_HOURS, 100);
        q.setGenre("Horror");

        assertThat(QuestService.goalSentence(q, 100)).isEqualTo("Korku türünde 100 saat film izle");
    }
}
