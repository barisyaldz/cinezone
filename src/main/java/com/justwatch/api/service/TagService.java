package com.justwatch.api.service;

import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;
import static com.justwatch.api.service.AuditService.change;
import static com.justwatch.api.service.AuditService.detail;

import com.justwatch.api.dto.TagDto;
import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.Tag;
import com.justwatch.api.model.User;
import com.justwatch.api.model.UserTag;
import com.justwatch.api.repository.QuestLevelRepository;
import com.justwatch.api.repository.TagRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.UserTagRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Unvan (tag) yönetimi. ADMIN/SUPERADMIN elle oluşturur ve atar; ayrıca bir görevin
 * ödülü olan unvan, görevi tamamlayan kullanıcıya QuestService üzerinden
 * awardForQuest() ile otomatik verilir (assignedBy = null).
 */
@Service
public class TagService {

    private static final Pattern HEX_COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");
    private static final String DEFAULT_COLOR = "#7928ca";
    private static final Map<String, String> IMAGE_TYPES = Map.of(
            "image/png", "png", "image/jpeg", "jpg", "image/gif", "gif", "image/webp", "webp");
    private static final long MAX_IMAGE_SIZE = 1024 * 1024;
    /** /api/avatars/** herkese açık sunuluyor; unvan görselleri de oradan "tag_" önekiyle sunulur. */
    private static final String IMAGE_DIR = "C:/api/uploads/avatars/";

    private final TagRepository tagRepository;
    private final UserTagRepository userTagRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final QuestLevelRepository questLevelRepository;
    private final AuditService auditService;

    public TagService(TagRepository tagRepository,
                      UserTagRepository userTagRepository,
                      UserRepository userRepository,
                      NotificationService notificationService,
                      QuestLevelRepository questLevelRepository,
                      AuditService auditService) {
        this.tagRepository = tagRepository;
        this.userTagRepository = userTagRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.questLevelRepository = questLevelRepository;
        this.auditService = auditService;
    }

    public List<TagDto> listAll() {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : userTagRepository.countPerTag()) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return tagRepository.findAllByOrderByNameAsc().stream()
                .map(t -> toDto(t, counts.getOrDefault(t.getId(), 0L), null))
                .toList();
    }

    @Transactional
    public TagDto create(Long callerId, TagInput in) {
        String name = validate(in);
        if (tagRepository.existsByNameIgnoreCase(name)) {
            throw new IllegalArgumentException("Bu isimde bir unvan zaten var.");
        }
        Tag tag = new Tag();
        apply(tag, in, name);
        tag.setCreatedBy(callerId);
        tag = tagRepository.save(tag);
        auditService.record(AuditAction.TAG_CREATE, target(tag), detail("Açıklama", tag.getDescription()),
                detail("Simge", tag.getIcon()), detail("Renk", tag.getColor()));
        return toDto(tag, 0L, null);
    }

    @Transactional
    public TagDto update(Long tagId, TagInput in) {
        Tag tag = requireTag(tagId);
        String name = validate(in);
        if (tagRepository.existsByNameIgnoreCaseAndIdNot(name, tagId)) {
            throw new IllegalArgumentException("Bu isimde bir unvan zaten var.");
        }
        String oldName = tag.getName(), oldDescription = tag.getDescription(), oldIcon = tag.getIcon(), oldColor = tag.getColor();
        String oldImage = tag.getImageUrl();
        apply(tag, in, name);
        tag = tagRepository.save(tag);
        auditService.record(AuditAction.TAG_UPDATE, target(tag), change("Ad", oldName, tag.getName()),
                change("Açıklama", oldDescription, tag.getDescription()), change("Simge", oldIcon, tag.getIcon()),
                change("Renk", oldColor, tag.getColor()), change("Görsel", oldImage, tag.getImageUrl()));
        return toDto(tag, null, null);
    }

    /** Unvanı siler, tüm kullanıcılardan kaldırır; ödülü bu unvan olan görev seviyeleri ödülsüz kalır. */
    @Transactional
    public void delete(Long tagId) {
        auditService.record(AuditAction.TAG_DELETE, target(requireTag(tagId)));
        userTagRepository.deleteByTagId(tagId);
        questLevelRepository.clearRewardTag(tagId);
        tagRepository.deleteById(tagId);
    }

    public String uploadImage(MultipartFile file, String baseUrl) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Dosya boş olamaz.");
        String ext = IMAGE_TYPES.get(file.getContentType());
        if (ext == null) throw new IllegalArgumentException("Sadece PNG, JPEG, GIF veya WebP yüklenebilir.");
        if (file.getSize() > MAX_IMAGE_SIZE) throw new IllegalArgumentException("Unvan görseli en fazla 1 MB olabilir.");

        String filename = "tag_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
        try {
            Path dir = Paths.get(IMAGE_DIR);
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("Görsel kaydedilemedi.");
        }
        return baseUrl + "/api/avatars/" + filename;
    }

    public List<TagDto> tagsOfUser(Long userId) {
        List<UserTag> links = userTagRepository.findByUserIdOrderByAssignedAtAsc(userId);
        if (links.isEmpty()) return List.of();
        Map<Long, Tag> tags = tagRepository.findAllById(links.stream().map(UserTag::getTagId).toList())
                .stream().collect(Collectors.toMap(Tag::getId, t -> t));
        List<TagDto> out = new ArrayList<>();
        for (UserTag link : links) {
            Tag t = tags.get(link.getTagId());
            if (t != null) out.add(toDto(t, link));
        }
        return out;
    }

    /** Birden çok kullanıcının unvanları; liste ekranlarında N+1 olmaması için tek sorgu. */
    public Map<Long, List<TagDto>> tagsOfUsers(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) return Map.of();
        List<UserTag> links = userTagRepository.findByUserIdIn(userIds);
        if (links.isEmpty()) return Map.of();
        Map<Long, Tag> tags = tagRepository.findAllById(links.stream().map(UserTag::getTagId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Tag::getId, t -> t));
        Map<Long, List<TagDto>> out = new HashMap<>();
        links.stream()
                .sorted(Comparator.comparing(UserTag::getAssignedAt))
                .forEach(l -> {
                    Tag t = tags.get(l.getTagId());
                    if (t != null) out.computeIfAbsent(l.getUserId(), k -> new ArrayList<>())
                            .add(toDto(t, l));
                });
        return out;
    }

    @Transactional
    public List<TagDto> assign(Long assignedBy, Long userId, Long tagId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));
        Tag tag = requireTag(tagId);
        if (!userTagRepository.existsByUserIdAndTagId(userId, tagId)) {
            userTagRepository.save(new UserTag(user.getId(), tag.getId(), assignedBy));
            notificationService.create(user.getId(), "TAG_ASSIGNED",
                    "Yeni unvan kazandınız: " + tag.getName(),
                    tag.getDescription() != null && !tag.getDescription().isBlank()
                            ? tag.getDescription()
                            : "Profilinizde artık bu unvan görünüyor.",
                    tag.getId(), "/profile");
            auditService.record(AuditAction.TAG_ASSIGN, AuditTarget.user(user), detail("Unvan", tag.getName()));
        }
        return tagsOfUser(userId);
    }

    /**
     * Görev ödülü: kullanıcıda yoksa unvanı verir ve "görevi tamamladınız" bildirimi gönderir.
     * Unvan silinmişse ya da zaten varsa hiçbir şey yapmaz. Verildiyse true döner.
     */
    @Transactional
    public boolean awardForQuest(Long userId, Long tagId, String questTitle) {
        if (userTagRepository.existsByUserIdAndTagId(userId, tagId)) return false;
        Tag tag = tagRepository.findById(tagId).orElse(null);
        if (tag == null) return false;
        userTagRepository.save(new UserTag(userId, tagId, null));
        String icon = tag.getIcon() != null ? tag.getIcon() + " " : "";
        notificationService.create(userId, "TAG_ASSIGNED",
                "Yeni unvan kazandınız: " + icon + tag.getName(),
                "\"" + questTitle + "\" görevini tamamladınız. Profilinizden bu unvanı kullanmaya başlayabilirsiniz.",
                tag.getId(), "/profile");
        return true;
    }

    /** Kullanıcı kazandığı unvanlardan birini adının yanında kullanır; öncekini bırakır. */
    @Transactional
    public List<TagDto> equip(Long userId, Long tagId) {
        List<UserTag> links = userTagRepository.findByUserIdOrderByAssignedAtAsc(userId);
        if (links.stream().noneMatch(l -> l.getTagId().equals(tagId))) {
            throw new NotFoundException("Bu unvana sahip değilsiniz.");
        }
        // Toplu UPDATE yerine bellekte: aynı işlemdeki yönetilen nesneler bayat kalmasın.
        links.forEach(l -> l.setEquipped(l.getTagId().equals(tagId)));
        userTagRepository.saveAll(links);
        return tagsOfUser(userId);
    }

    @Transactional
    public List<TagDto> unequip(Long userId) {
        List<UserTag> links = userTagRepository.findByUserIdOrderByAssignedAtAsc(userId);
        links.forEach(l -> l.setEquipped(false));
        userTagRepository.saveAll(links);
        return tagsOfUser(userId);
    }

    public Optional<TagDto> find(Long tagId) {
        return tagId == null ? Optional.empty() : tagRepository.findById(tagId).map(t -> toDto(t, null, null));
    }

    @Transactional
    public List<TagDto> unassign(Long userId, Long tagId) {
        userTagRepository.findByUserIdAndTagId(userId, tagId).ifPresent(link -> {
            userTagRepository.delete(link);
            userRepository.findById(userId).ifPresent(user -> auditService.record(AuditAction.TAG_UNASSIGN,
                    AuditTarget.user(user), detail("Unvan", tagRepository.findById(tagId).map(Tag::getName).orElse("#" + tagId))));
        });
        return tagsOfUser(userId);
    }

    // ------------------------------------------------------------ yardımcılar

    private static AuditTarget target(Tag tag) {
        return AuditTarget.of("TAG", tag.getId(), tag.getName());
    }

    private Tag requireTag(Long tagId) {
        return tagRepository.findById(tagId).orElseThrow(() -> new NotFoundException("Unvan bulunamadı."));
    }

    private String validate(TagInput in) {
        if (in == null || in.name() == null || in.name().isBlank()) {
            throw new IllegalArgumentException("Unvan adı zorunludur.");
        }
        String name = in.name().trim();
        if (name.length() < 2 || name.length() > 40) {
            throw new IllegalArgumentException("Unvan adı 2-40 karakter arasında olmalıdır.");
        }
        if (in.description() != null && in.description().trim().length() > 200) {
            throw new IllegalArgumentException("Açıklama en fazla 200 karakter olabilir.");
        }
        if (in.icon() != null && in.icon().trim().length() > 16) {
            throw new IllegalArgumentException("Simge en fazla 16 karakter olabilir (bir emoji yeterli).");
        }
        if (in.color() != null && !in.color().isBlank() && !HEX_COLOR.matcher(in.color().trim()).matches()) {
            throw new IllegalArgumentException("Renk #RRGGBB biçiminde olmalıdır.");
        }
        if (in.imageUrl() != null && in.imageUrl().length() > 500) {
            throw new IllegalArgumentException("Görsel adresi çok uzun.");
        }
        return name;
    }

    private void apply(Tag tag, TagInput in, String name) {
        tag.setName(name);
        tag.setDescription(blankToNull(in.description()));
        tag.setIcon(blankToNull(in.icon()));
        tag.setImageUrl(blankToNull(in.imageUrl()));
        tag.setColor(in.color() == null || in.color().isBlank() ? DEFAULT_COLOR : in.color().trim());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private TagDto toDto(Tag t, Long userCount, java.time.LocalDateTime assignedAt) {
        return new TagDto(t.getId(), t.getName(), t.getDescription(), t.getIcon(), t.getImageUrl(),
                t.getColor(), userCount, assignedAt, null);
    }

    private TagDto toDto(Tag t, UserTag link) {
        return new TagDto(t.getId(), t.getName(), t.getDescription(), t.getIcon(), t.getImageUrl(),
                t.getColor(), null, link.getAssignedAt(), link.isEquipped());
    }

    public record TagInput(String name, String description, String icon, String imageUrl, String color) {}
}
