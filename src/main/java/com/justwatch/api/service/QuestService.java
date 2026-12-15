package com.justwatch.api.service;

import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;
import static com.justwatch.api.service.AuditService.change;
import static com.justwatch.api.service.AuditService.detail;

import com.justwatch.api.dto.QuestDto;
import com.justwatch.api.dto.TagDto;
import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.Quest;
import com.justwatch.api.model.QuestBaseline;
import com.justwatch.api.model.QuestLevel;
import com.justwatch.api.model.QuestType;
import com.justwatch.api.repository.*;
import com.justwatch.api.util.GenreLabels;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Seviyeli görevler. Bir görevin 1-10 seviyesi olur; her seviyenin hedefi bir öncekinden
 * büyüktür ve isteğe bağlı bir ödül unvanı vardır (örn. 10 → 50 → 100 → 250 saat).
 * Kullanıcı tek kart görür ve sıradaki seviyeye doğru ilerler.
 *
 * İlerleme her istekte mevcut tablolardan hesaplanır: (tür, film türü) başına tek
 * COUNT/SUM sorgusu, aynı ölçüye sahip birden çok görev olsa da bir kez çalışır.
 * Görevden önceki aktivite sayılmaz: ilerleme = ölçü - baseline (QuestBaseline). Baseline
 * görev aktifleşince yazılır; pasifken ilerleme dondurulur, pasif dönemde yapılanlar sayılmaz.
 * İzleme görevleri filmin konumunu değil gerçek oynatma süresini (VideoWatchTime) sayar:
 * ileri sarma ve 2x hız süre kazandırmaz; açıp kapatılan film "izlendi" sayılmaz.
 *
 * Tamamlanan seviyelerin unvanları otomatik verilir. Bu üç yerde kontrol edilir:
 * kullanıcı Görevler sayfasını açınca, görev kaydedilince (hedefi zaten geçmiş
 * kullanıcılar için) ve periyodik taramada.
 */
@Service
public class QuestService {

    private static final Logger log = LoggerFactory.getLogger(QuestService.class);
    static final int MAX_LEVELS = 10;
    /** Sohbet puanı: karşılıklı sohbetlerde gönderilen her 100 mesaj 1 puan. */
    static final long MESSAGES_PER_POINT = 100;

    private final QuestRepository questRepository;
    private final QuestLevelRepository questLevelRepository;
    private final QuestBaselineRepository questBaselineRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final TagService tagService;
    private final VideoRepository videoRepository;
    private final VideoCommentRepository videoCommentRepository;
    private final VideoWatchTimeRepository videoWatchTimeRepository;
    private final VideoRatingRepository videoRatingRepository;
    private final VideoLikeRepository videoLikeRepository;
    private final MustWatchRepository mustWatchRepository;
    private final MessageRepository messageRepository;
    private final AuditService auditService;

    public QuestService(QuestRepository questRepository,
                        QuestLevelRepository questLevelRepository,
                        QuestBaselineRepository questBaselineRepository,
                        UserRepository userRepository,
                        NotificationService notificationService,
                        TagService tagService,
                        VideoRepository videoRepository,
                        VideoCommentRepository videoCommentRepository,
                        VideoWatchTimeRepository videoWatchTimeRepository,
                        VideoRatingRepository videoRatingRepository,
                        VideoLikeRepository videoLikeRepository,
                        MustWatchRepository mustWatchRepository,
                        MessageRepository messageRepository,
                        AuditService auditService) {
        this.questRepository = questRepository;
        this.questLevelRepository = questLevelRepository;
        this.questBaselineRepository = questBaselineRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.tagService = tagService;
        this.videoRepository = videoRepository;
        this.videoCommentRepository = videoCommentRepository;
        this.videoWatchTimeRepository = videoWatchTimeRepository;
        this.videoRatingRepository = videoRatingRepository;
        this.videoLikeRepository = videoLikeRepository;
        this.mustWatchRepository = mustWatchRepository;
        this.messageRepository = messageRepository;
        this.auditService = auditService;
    }

    public List<Map<String, Object>> types() {
        return Arrays.stream(QuestType.values())
                .map(t -> Map.<String, Object>of("code", t.name(), "label", t.getLabel(), "unit", t.getUnit(),
                        "emoji", t.getEmoji(), "genreFilter", t.isGenreFilter()))
                .toList();
    }

    /** Görev formundaki film türü seçimi: katalogdaki tekil türler, Türkçe adlarıyla. */
    public List<Map<String, String>> genres() {
        TreeSet<String> unique = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String raw : videoRepository.findAllDistinctGenres()) {
            for (String g : raw.split(",")) {
                if (!g.isBlank()) unique.add(g.trim());
            }
        }
        return unique.stream()
                .map(g -> Map.of("value", g, "label", GenreLabels.tr(g)))
                .sorted(Comparator.comparing(m -> m.get("label"), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    // ------------------------------------------------------------ kullanıcı

    /** Aktif görevler + ilerleme; tamamlanmış ama ödülü henüz verilmemiş unvanları da verir. */
    @Transactional
    public List<QuestDto> questsForUser(Long userId) {
        List<Quest> quests = questRepository.findByActiveTrueOrderByCreatedAtDesc();
        Map<Long, List<QuestLevel>> levels = levelsOf(quests);
        Map<Long, TagDto> rewards = rewardTags(levels);
        Map<Long, Long> baselines = quests.isEmpty() ? Map.of() : questBaselineRepository
                .findByUserIdAndQuestIdIn(userId, quests.stream().map(Quest::getId).toList()).stream()
                .collect(Collectors.toMap(QuestBaseline::getQuestId, QuestBaseline::getBaseline));
        Map<String, Long> cache = new HashMap<>();
        return quests.stream().map(q -> {
            List<QuestLevel> ls = levels.getOrDefault(q.getId(), List.of());
            long p = progressOf(q, userId, cache, baselines.getOrDefault(q.getId(), 0L));
            awardReached(q, ls, userId, p);
            return toUserDto(q, ls, rewards, p);
        }).toList();
    }

    /** Görevler sayfasını hiç açmayan kullanıcılar için: ödüllü seviyeleri herkes için tarar. */
    @Scheduled(initialDelayString = "${app.quests.award-initial-delay-ms:120000}",
               fixedDelayString = "${app.quests.award-interval-ms:600000}")
    @Transactional
    public void awardCompletedQuests() {
        List<Quest> quests = questRepository.findByActiveTrueOrderByCreatedAtDesc();
        Map<Long, List<QuestLevel>> levels = levelsOf(quests);
        List<Quest> rewarding = quests.stream().filter(q -> hasReward(levels.get(q.getId()))).toList();
        if (rewarding.isEmpty()) return;
        Map<Long, Map<Long, Long>> baselines = baselinesOf(rewarding.stream().map(Quest::getId).toList());
        int awarded = 0;
        for (Long userId : userRepository.findEnabledIds()) {
            awarded += awardFor(rewarding, levels, baselines, userId);
        }
        if (awarded > 0) log.info("Görev taraması: {} unvan verildi", awarded);
    }

    private int awardFor(List<Quest> quests, Map<Long, List<QuestLevel>> levels,
                         Map<Long, Map<Long, Long>> baselines, Long userId) {
        Map<String, Long> cache = new HashMap<>();
        int awarded = 0;
        for (Quest q : quests) {
            long baseline = baselines.getOrDefault(q.getId(), Map.of()).getOrDefault(userId, 0L);
            awarded += awardReached(q, levels.getOrDefault(q.getId(), List.of()), userId,
                    progressOf(q, userId, cache, baseline));
        }
        return awarded;
    }

    /** Ulaşılan her seviyenin unvanını verir (zaten varsa atlanır); verilen unvan sayısını döndürür. */
    private int awardReached(Quest q, List<QuestLevel> levels, Long userId, long progress) {
        int awarded = 0;
        for (QuestLevel l : levels) {
            if (l.getRewardTagId() != null && progress >= l.getTarget()
                    && tagService.awardForQuest(userId, l.getRewardTagId(), levelTitle(q, l, levels.size()))) {
                awarded++;
            }
        }
        return awarded;
    }

    /** Görevin başlangıcından bu yana ilerleme (ölçü - baseline, en az 0). */
    private long progressOf(Quest q, Long userId, Map<String, Long> cache, long baseline) {
        return Math.max(0, measureOf(q, userId, cache) - baseline);
    }

    private long measureOf(Quest q, Long userId, Map<String, Long> cache) {
        String genre = q.getType().isGenreFilter() ? q.getGenre() : null;
        return cache.computeIfAbsent(q.getType() + "|" + (genre == null ? "" : genre.toLowerCase(Locale.ROOT)),
                k -> measure(q.getType(), genre, userId));
    }

    long measure(QuestType type, Long userId) {
        return measure(type, null, userId);
    }

    long measure(QuestType type, String genre, Long userId) {
        if (genre == null || !type.isGenreFilter()) {
            return switch (type) {
                case COMMENT_COUNT -> videoCommentRepository.countQuestComments(userId);
                case WATCH_HOURS -> videoWatchTimeRepository.sumWatchedSeconds(userId) / 3600;
                case FILMS_WATCHED -> videoWatchTimeRepository.countWatchedFilms(userId);
                case RATING_COUNT -> videoRatingRepository.countByUserId(userId);
                case LIKE_COUNT -> videoLikeRepository.countByUserId(userId);
                case MUST_WATCH_COUNT -> mustWatchRepository.countByUserId(userId);
                case MESSAGE_PARTNERS -> messageRepository.countMutualConversationPartners(userId);
                case MESSAGE_POINTS -> messageRepository.countMutualMessagesSent(userId) / MESSAGES_PER_POINT;
            };
        }
        return switch (type) {
            case COMMENT_COUNT -> videoCommentRepository.countQuestCommentsByGenre(userId, genre);
            case WATCH_HOURS -> videoWatchTimeRepository.sumWatchedSecondsByGenre(userId, genre) / 3600;
            case FILMS_WATCHED -> videoWatchTimeRepository.countWatchedFilmsByGenre(userId, genre);
            case RATING_COUNT -> videoRatingRepository.countByUserIdAndGenre(userId, genre);
            case LIKE_COUNT -> videoLikeRepository.countByUserIdAndGenre(userId, genre);
            case MUST_WATCH_COUNT -> mustWatchRepository.countByUserIdAndGenre(userId, genre);
            case MESSAGE_PARTNERS, MESSAGE_POINTS -> measure(type, null, userId); // türe bağlı değil
        };
    }

    // ------------------------------------------------------------ yönetim

    public List<QuestDto> listAll() {
        List<Quest> quests = questRepository.findAllByOrderByCreatedAtDesc();
        Map<Long, List<QuestLevel>> levels = levelsOf(quests);
        Map<Long, TagDto> rewards = rewardTags(levels);
        return quests.stream().map(q -> toAdminDto(q, levels.getOrDefault(q.getId(), List.of()), rewards)).toList();
    }

    /**
     * Görevi seviyeleriyle oluşturur (istenen seviyelerin unvanları da aynı anda) ve tüm aktif
     * kullanıcılara "yeni görev" bildirimi gönderir. İlerleme bu andan itibaren sayılır.
     */
    @Transactional
    public QuestDto create(Long callerId, QuestInput in) {
        validate(in);
        Quest q = new Quest();
        applyFields(q, in);
        q.setActive(true);
        q.setCreatedBy(callerId);
        q.setAnnouncedAt(LocalDateTime.now());
        q = questRepository.save(q);
        List<QuestLevel> levels = saveLevels(q, in.levels(), callerId);

        startProgress(q);
        announce(q, levels, userRepository.findEnabledIds());
        auditService.record(AuditAction.QUEST_CREATE, target(q), detail("Hedef", describeGoal(q, levels)));
        return toAdminDto(q, levels, rewardTags(Map.of(q.getId(), levels)));
    }

    private void announce(Quest q, List<QuestLevel> levels, List<Long> userIds) {
        notificationService.createForUsers(userIds, "NEW_QUEST",
                "Yeni görev: " + q.getTitle(),
                describeGoal(q, levels),
                q.getId(), "/quests");
    }

    /**
     * Seviyeler baştan yazılır; kullanıcıların daha önce kazandığı unvanlar korunur.
     * Görev türü veya film türü değişirse ölçülen şey değiştiği için ilerleme sıfırlanır.
     */
    @Transactional
    public QuestDto update(Long callerId, Long questId, QuestInput in) {
        validate(in);
        Quest q = requireQuest(questId);
        QuestType oldType = q.getType();
        String oldGenre = q.getGenre();
        String oldTitle = q.getTitle();
        String oldGoal = describeGoal(q, questLevelRepository.findByQuestIdOrderByLevelNoAsc(questId));
        applyFields(q, in);
        if (oldType != q.getType() || !Objects.equals(oldGenre, q.getGenre())) {
            questBaselineRepository.deleteByQuestId(q.getId());
            if (Boolean.TRUE.equals(q.getActive())) startProgress(q);
        }
        q = questRepository.save(q);
        questLevelRepository.deleteByQuestId(q.getId());
        questLevelRepository.flush();
        List<QuestLevel> levels = saveLevels(q, in.levels(), callerId);
        if (Boolean.TRUE.equals(q.getActive())) awardAlreadyReached(q, levels, userRepository.findEnabledIds());
        auditService.record(AuditAction.QUEST_UPDATE, target(q), change("Ad", oldTitle, q.getTitle()),
                change("Hedef", oldGoal, describeGoal(q, levels)));
        return toAdminDto(q, levels, rewardTags(Map.of(q.getId(), levels)));
    }

    @Transactional
    public QuestDto setActive(Long questId, boolean active) {
        Quest q = requireQuest(questId);
        boolean changed = active != Boolean.TRUE.equals(q.getActive());
        q.setActive(active);
        if (changed) {
            if (active) startProgress(q);
            else freezeProgress(q);
        }
        // Pasif oluşturulmuş (hiç duyurulmamış) görev ilk aktifleştirmede duyurulur.
        boolean firstAnnouncement = active && q.getAnnouncedAt() == null;
        if (firstAnnouncement) q.setAnnouncedAt(LocalDateTime.now());
        q = questRepository.save(q);
        List<QuestLevel> levels = questLevelRepository.findByQuestIdOrderByLevelNoAsc(q.getId());
        if (active) {
            List<Long> userIds = userRepository.findEnabledIds();
            if (firstAnnouncement) announce(q, levels, userIds);
            awardAlreadyReached(q, levels, userIds);
        }
        if (changed) auditService.record(active ? AuditAction.QUEST_ENABLE : AuditAction.QUEST_DISABLE, target(q));
        return toAdminDto(q, levels, rewardTags(Map.of(q.getId(), levels)));
    }

    @Transactional
    public void delete(Long questId) {
        Quest q = requireQuest(questId);
        auditService.record(AuditAction.QUEST_DELETE, target(q),
                detail("Hedef", describeGoal(q, questLevelRepository.findByQuestIdOrderByLevelNoAsc(questId))));
        questLevelRepository.deleteByQuestId(q.getId());
        questBaselineRepository.deleteByQuestId(q.getId());
        questRepository.delete(q);
    }

    // ------------------------------------------------------------ yardımcılar

    private void awardAlreadyReached(Quest q, List<QuestLevel> levels, List<Long> userIds) {
        if (!hasReward(levels)) return;
        Map<Long, List<QuestLevel>> byQuest = Map.of(q.getId(), levels);
        Map<Long, Map<Long, Long>> baselines = baselinesOf(List.of(q.getId()));
        for (Long userId : userIds) awardFor(List.of(q), byQuest, baselines, userId);
    }

    /**
     * Görev aktifleşince: her kullanıcı için baseline = şu anki ölçü - dondurulmuş ilerleme.
     * İlk aktifleşmede ilerleme 0'dan başlar; pasif dönemde yapılanlar sayılmaz.
     */
    private void startProgress(Quest q) {
        Map<Long, QuestBaseline> rows = baselineRowsOf(q);
        List<QuestBaseline> out = new ArrayList<>();
        for (Long userId : userRepository.findAllIds()) {
            QuestBaseline b = rows.computeIfAbsent(userId, id -> new QuestBaseline(q.getId(), id));
            long frozen = b.getFrozenProgress() != null ? b.getFrozenProgress() : 0;
            b.setBaseline(measureOf(q, userId, new HashMap<>()) - frozen);
            b.setFrozenProgress(null);
            out.add(b);
        }
        questBaselineRepository.saveAll(out);
    }

    /** Görev pasife alınınca her kullanıcının o ana kadarki ilerlemesi dondurulur. */
    private void freezeProgress(Quest q) {
        Map<Long, QuestBaseline> rows = baselineRowsOf(q);
        List<QuestBaseline> out = new ArrayList<>();
        for (Long userId : userRepository.findAllIds()) {
            QuestBaseline b = rows.computeIfAbsent(userId, id -> new QuestBaseline(q.getId(), id));
            b.setFrozenProgress(Math.max(0, measureOf(q, userId, new HashMap<>()) - b.getBaseline()));
            out.add(b);
        }
        questBaselineRepository.saveAll(out);
    }

    private Map<Long, QuestBaseline> baselineRowsOf(Quest q) {
        return questBaselineRepository.findByQuestId(q.getId()).stream()
                .collect(Collectors.toMap(QuestBaseline::getUserId, b -> b, (a, b) -> a, HashMap::new));
    }

    /** questId -> (userId -> baseline); satırı olmayan kullanıcının baseline'ı 0. */
    private Map<Long, Map<Long, Long>> baselinesOf(Collection<Long> questIds) {
        Map<Long, Map<Long, Long>> out = new HashMap<>();
        for (QuestBaseline b : questBaselineRepository.findByQuestIdIn(questIds)) {
            out.computeIfAbsent(b.getQuestId(), k -> new HashMap<>()).put(b.getUserId(), b.getBaseline());
        }
        return out;
    }

    private static boolean hasReward(List<QuestLevel> levels) {
        return levels != null && levels.stream().anyMatch(l -> l.getRewardTagId() != null);
    }

    private Map<Long, List<QuestLevel>> levelsOf(List<Quest> quests) {
        if (quests.isEmpty()) return Map.of();
        return questLevelRepository.findByQuestIdInOrderByQuestIdAscLevelNoAsc(
                        quests.stream().map(Quest::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(QuestLevel::getQuestId, LinkedHashMap::new, Collectors.toList()));
    }

    private Map<Long, TagDto> rewardTags(Map<Long, List<QuestLevel>> levels) {
        Map<Long, TagDto> out = new HashMap<>();
        levels.values().stream().flatMap(List::stream)
                .map(QuestLevel::getRewardTagId)
                .filter(Objects::nonNull)
                .distinct()
                .forEach(id -> tagService.find(id).ifPresent(t -> out.put(id, t)));
        return out;
    }

    private Quest requireQuest(Long id) {
        return questRepository.findById(id).orElseThrow(() -> new NotFoundException("Görev bulunamadı."));
    }

    private void validate(QuestInput in) {
        if (in == null || in.title() == null || in.title().isBlank()) {
            throw new IllegalArgumentException("Görev başlığı zorunludur.");
        }
        String title = in.title().trim();
        if (title.length() < 3 || title.length() > 80) {
            throw new IllegalArgumentException("Görev başlığı 3-80 karakter arasında olmalıdır.");
        }
        if (in.description() != null && in.description().trim().length() > 300) {
            throw new IllegalArgumentException("Açıklama en fazla 300 karakter olabilir.");
        }
        if (in.type() == null) throw new IllegalArgumentException("Görev türü seçilmelidir.");
        if (in.genre() != null && in.genre().trim().length() > 60) {
            throw new IllegalArgumentException("Film türü en fazla 60 karakter olabilir.");
        }
        List<LevelInput> levels = in.levels();
        if (levels == null || levels.isEmpty()) throw new IllegalArgumentException("En az bir seviye eklenmelidir.");
        if (levels.size() > MAX_LEVELS) {
            throw new IllegalArgumentException("Bir görev en fazla " + MAX_LEVELS + " seviyeli olabilir.");
        }
        int previous = 0;
        for (int i = 0; i < levels.size(); i++) {
            Integer target = levels.get(i) == null ? null : levels.get(i).target();
            if (target == null || target < 1 || target > 100000) {
                throw new IllegalArgumentException((i + 1) + ". seviyenin hedefi 1 ile 100.000 arasında olmalıdır.");
            }
            if (target <= previous) {
                throw new IllegalArgumentException((i + 1) + ". seviyenin hedefi bir önceki seviyeden büyük olmalıdır.");
            }
            previous = target;
            Long tagId = levels.get(i).rewardTagId();
            if (levels.get(i).newTag() == null && tagId != null && tagService.find(tagId).isEmpty()) {
                throw new NotFoundException((i + 1) + ". seviyenin ödül unvanı bulunamadı.");
            }
        }
    }

    private void applyFields(Quest q, QuestInput in) {
        q.setTitle(in.title().trim());
        q.setDescription(in.description() == null || in.description().isBlank() ? null : in.description().trim());
        q.setType(in.type());
        q.setGenre(in.genre() == null || in.genre().isBlank() || !in.type().isGenreFilter() ? null : in.genre().trim());
        q.setTarget(in.levels().get(in.levels().size() - 1).target());
    }

    /** Seviyeleri kaydeder; newTag verilmiş seviyeler için unvanı da oluşturur. */
    private List<QuestLevel> saveLevels(Quest q, List<LevelInput> inputs, Long callerId) {
        List<QuestLevel> out = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            LevelInput li = inputs.get(i);
            Long tagId = li.newTag() != null ? tagService.create(callerId, li.newTag()).id() : li.rewardTagId();
            out.add(questLevelRepository.save(new QuestLevel(q.getId(), i + 1, li.target(), tagId)));
        }
        return out;
    }

    private String levelTitle(Quest q, QuestLevel l, int levelCount) {
        return levelCount > 1 ? q.getTitle() + " (Seviye " + l.getLevelNo() + ")" : q.getTitle();
    }

    private static AuditTarget target(Quest q) {
        return AuditTarget.of("QUEST", q.getId(), q.getTitle());
    }

    private String describeGoal(Quest q, List<QuestLevel> levels) {
        String goal;
        if (levels.isEmpty()) return q.getTitle();
        if (levels.size() == 1) {
            goal = goalSentence(q, levels.get(0).getTarget());
        } else {
            goal = levels.size() + " seviye: " + goalSentence(q, levels.get(0).getTarget())
                    + " ile başla, son seviye " + levels.get(levels.size() - 1).getTarget() + " " + q.getType().getUnit();
        }
        return q.getDescription() != null ? q.getDescription() + " (" + goal + ")" : goal;
    }

    /** Okunur hedef cümlesi, örn. "Korku türünde 100 saat film izle". */
    static String goalSentence(Quest q, int target) {
        String scope = q.getGenre() != null ? GenreLabels.tr(q.getGenre()) + " türünde " : "";
        String n = target + " ";
        return switch (q.getType()) {
            case WATCH_HOURS -> scope + n + "saat film izle";
            case FILMS_WATCHED -> scope + n + "farklı film izle";
            case COMMENT_COUNT -> scope + n + "filme yorum yap";
            case LIKE_COUNT -> scope + n + "film beğen";
            case RATING_COUNT -> scope + n + "film puanla";
            case MUST_WATCH_COUNT -> scope + n + "filmi Mutlaka İzlemelisin listene ekle";
            case MESSAGE_PARTNERS -> n + "farklı kişiyle karşılıklı sohbet et";
            case MESSAGE_POINTS -> n + "sohbet puanı kazan (100 karşılıklı mesaj = 1 puan)";
        };
    }

    private QuestDto toAdminDto(Quest q, List<QuestLevel> levels, Map<Long, TagDto> rewards) {
        List<QuestDto.Level> ls = levels.stream()
                .map(l -> new QuestDto.Level(l.getLevelNo(), l.getTarget(), rewards.get(l.getRewardTagId()), null))
                .toList();
        return dto(q, ls, q.getTarget(), null, null, null);
    }

    private QuestDto toUserDto(Quest q, List<QuestLevel> levels, Map<Long, TagDto> rewards, long progress) {
        List<QuestDto.Level> ls = levels.stream()
                .map(l -> new QuestDto.Level(l.getLevelNo(), l.getTarget(), rewards.get(l.getRewardTagId()),
                        progress >= l.getTarget()))
                .toList();
        // Üzerinde çalışılan seviye: ilk tamamlanmamış seviye; hepsi bittiyse son seviye.
        QuestLevel current = levels.stream().filter(l -> progress < l.getTarget()).findFirst()
                .orElse(levels.isEmpty() ? null : levels.get(levels.size() - 1));
        int target = current != null ? current.getTarget() : q.getTarget();
        boolean done = progress >= q.getTarget();
        return dto(q, ls, target, current != null ? current.getLevelNo() : 1, Math.min(progress, target), done);
    }

    private QuestDto dto(Quest q, List<QuestDto.Level> levels, int target, Integer currentLevel,
                         Long progress, Boolean completed) {
        QuestType t = q.getType();
        return new QuestDto(q.getId(), q.getTitle(), q.getDescription(), t.name(),
                t.getLabel(), t.getEmoji(), t.getUnit(), q.getGenre(), GenreLabels.tr(q.getGenre()),
                Boolean.TRUE.equals(q.getActive()), q.getCreatedAt(), levels, target,
                currentLevel, progress, completed);
    }

    public record QuestInput(String title, String description, QuestType type, String genre,
                             List<LevelInput> levels) {}

    /**
     * rewardTagId: var olan unvan; newTag: seviyeyle birlikte oluşturulacak unvan
     * (ikisi birden gelirse newTag kazanır); ikisi de yoksa seviye ödülsüzdür.
     */
    public record LevelInput(Integer target, Long rewardTagId, TagService.TagInput newTag) {}
}
