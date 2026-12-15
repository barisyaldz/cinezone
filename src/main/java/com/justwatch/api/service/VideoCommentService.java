package com.justwatch.api.service;

import java.util.stream.Collectors;
import java.util.Map;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.repository.CommentLikeRepository;
import com.justwatch.api.model.Video;
import com.justwatch.api.mapper.VideoMapper;
import com.justwatch.api.dto.MyCommentDto;
import com.justwatch.api.exception.ForbiddenException;

import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.model.VideoComment;
import com.justwatch.api.repository.VideoCommentRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class VideoCommentService {

    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final VideoCommentRepository videoCommentRepository;
    private final WatchGateService watchGateService;
    private final CommentQualityClassifier qualityClassifier;
    private final ModerationService moderationService;
    private final CommentRemovalService commentRemovalService;
    private final CommentLikeRepository commentLikeRepository;
    private final VideoRepository videoRepository;
    private final ActionThrottleService actionThrottleService;

    public VideoCommentService(VideoCommentRepository videoCommentRepository,
                               WatchGateService watchGateService,
                               CommentQualityClassifier qualityClassifier,
                               ModerationService moderationService,
                               CommentRemovalService commentRemovalService,
                               CommentLikeRepository commentLikeRepository,
                               VideoRepository videoRepository,
                               ActionThrottleService actionThrottleService) {
        this.videoCommentRepository = videoCommentRepository;
        this.watchGateService = watchGateService;
        this.qualityClassifier = qualityClassifier;
        this.moderationService = moderationService;
        this.commentRemovalService = commentRemovalService;
        this.commentLikeRepository = commentLikeRepository;
        this.videoRepository = videoRepository;
        this.actionThrottleService = actionThrottleService;
    }

    /**
     * Ana yorum ekler. Kurallar: filmden en az 20 dk gerçekten izlenmiş olmalı (WatchGateService)
     * ve kullanıcı bir filme en fazla {@link WatchGateService#MAX_COMMENTS_PER_FILM} ana yorum
     * yazabilir. Yanıtlar bu sınıra ve yorum görevine sayılmaz.
     */
    @Transactional
    public VideoComment addComment(Long userId, Long videoId, String commentText) {
        if (userId == null) throw new RuntimeException("Kullanıcı bilgisi eksik.");
        if (videoId == null) throw new RuntimeException("Film bilgisi eksik.");
        if (commentText == null || commentText.isBlank()) throw new RuntimeException("Yorum boş olamaz.");

        moderationService.requireCanComment(userId);
        watchGateService.requireInteraction(userId, videoId, "Yorum yapmak");
        if (videoCommentRepository.countByUserIdAndVideoIdAndParentIdIsNull(userId, videoId)
                >= WatchGateService.MAX_COMMENTS_PER_FILM) {
            throw new RuntimeException("Bir filme en fazla " + WatchGateService.MAX_COMMENTS_PER_FILM
                    + " yorum yapabilirsin. Yorumlara yanıt vermeye devam edebilirsin.");
        }

        VideoComment comment = new VideoComment();
        comment.setUserId(userId);
        comment.setVideoId(videoId);
        comment.setComment(commentText.trim());
        comment.setIsEdited(false);
        comment.setCreatedAt(LocalDateTime.now());
        applyQuality(comment);

        return videoCommentRepository.save(comment);
    }

    /** Bir yoruma yanıt ekler (sınırsız, görev sayılmaz). parentId mutlaka root yorum olmalı. */
    @Transactional
    public VideoComment addReply(Long userId, Long parentCommentId, String commentText) {
        if (userId == null) throw new RuntimeException("Kullanıcı bilgisi eksik.");
        if (parentCommentId == null) throw new RuntimeException("Yanıtlanacak yorum belirtilmelidir.");
        if (commentText == null || commentText.isBlank()) throw new RuntimeException("Yanıt boş olamaz.");
        moderationService.requireCanComment(userId);

        VideoComment parent = videoCommentRepository.findById(parentCommentId)
                .orElseThrow(() -> new NotFoundException("Yorum bulunamadı."));

        if (parent.getParentId() != null) {
            throw new RuntimeException("Bir yanıta yanıt verilemez.");
        }
        watchGateService.requireInteraction(userId, parent.getVideoId(), "Yorumlara yanıt vermek");
        actionThrottleService.take(ActionThrottleService.Action.REPLY, userId);

        VideoComment reply = new VideoComment();
        reply.setUserId(userId);
        reply.setVideoId(parent.getVideoId());
        reply.setParentId(parentCommentId);
        reply.setComment(commentText.trim());
        reply.setIsEdited(false);
        reply.setCreatedAt(LocalDateTime.now());
        applyQuality(reply);

        return videoCommentRepository.save(reply);
    }

    /** Gereksiz yorum işaretini yazar; yorum yine yayınlanır, yalnız göreve sayılmaz. */
    private void applyQuality(VideoComment c) {
        CommentQualityClassifier.Verdict v = qualityClassifier.classify(c.getComment());
        c.setLowQuality(v.lowQuality());
        c.setQualityReason(v.reason());
        c.setQualitySource(v.source());
    }

    /** Yorumu düzenler. Sadece yorum sahibi düzenleyebilir. */
    @Transactional
    public VideoComment editComment(Long userId, Long commentId, String newText) {
        if (userId == null) throw new RuntimeException("Kullanıcı bilgisi eksik.");
        if (commentId == null) throw new RuntimeException("Yorum bilgisi eksik.");
        if (newText == null || newText.isBlank()) throw new RuntimeException("Yorum boş olamaz.");
        moderationService.requireCanComment(userId);

        VideoComment comment = videoCommentRepository.findById(commentId)
                .orElseThrow(() -> new NotFoundException("Yorum bulunamadı."));

        if (!userId.equals(comment.getUserId())) {
            throw new ForbiddenException("Bu işlem için yetkiniz yok.");
        }

        comment.setComment(newText.trim());
        comment.setIsEdited(true);
        applyQuality(comment); // "aaaa" yazıp sonra düzeltmek ya da tersi: karar yeni metne göre
        comment.setUpdatedAt(LocalDateTime.now());

        return videoCommentRepository.save(comment);
    }

    /** Videonun root yorumlarını sayfalı döner. */
    public Page<VideoComment> getRootCommentsByVideo(Long videoId, int page, int size) {
        if (videoId == null) throw new RuntimeException("Film bilgisi eksik.");
        int safePage = Math.max(page, DEFAULT_PAGE);
        int safeSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return videoCommentRepository.findByVideoIdAndParentIdIsNullOrderByCreatedAtDesc(videoId, pageable);
    }

    /** Bir yorumun yanıtlarını döner. */
    public List<VideoComment> getReplies(Long parentCommentId) {
        if (parentCommentId == null) throw new RuntimeException("Yorum bilgisi eksik.");
        return videoCommentRepository.findByParentIdOrderByCreatedAtAsc(parentCommentId);
    }

    /** Kullanıcının yorum ve yanıtları, yazıldıkları filmle birlikte; yorum sayısından bağımsız sabit sayıda sorgu. */
    public Page<MyCommentDto> getMyComments(Long userId, int page, int size) {
        if (userId == null) throw new RuntimeException("Kullanıcı bilgisi eksik.");
        int safeSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<VideoComment> comments = videoCommentRepository.findByUserIdOrderByCreatedAtDesc(
                userId, PageRequest.of(Math.max(page, DEFAULT_PAGE), safeSize));
        if (comments.isEmpty()) return comments.map(c -> null);

        List<Long> ids = comments.map(VideoComment::getId).getContent();
        Map<Long, Long> likes = toCounts(commentLikeRepository.countByCommentIdIn(ids));
        Map<Long, Long> replies = toCounts(videoCommentRepository.countRepliesByParentIdIn(ids));
        Map<Long, Video> videos = videoRepository
                .findAllById(comments.stream().map(VideoComment::getVideoId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Video::getId, v -> v));

        return comments.map(c -> {
            Video v = videos.get(c.getVideoId());
            return new MyCommentDto(c.getId(), c.getVideoId(),
                    v != null ? v.getTitle() : "Silinmiş film",
                    v != null ? VideoMapper.toCard(v).getPosterUrl() : null,
                    c.getComment(), c.getParentId() != null, Boolean.TRUE.equals(c.getIsEdited()), c.isSpoiler(),
                    c.getCreatedAt(), likes.getOrDefault(c.getId(), 0L), replies.getOrDefault(c.getId(), 0L));
        });
    }

    private static Map<Long, Long> toCounts(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(r -> (Long) r[0], r -> (Long) r[1]));
    }

    /** Kullanıcının kendi yorumunu, varsa yanıtları ve beğenileriyle birlikte siler. */
    @Transactional
    public void deleteMyComment(Long userId, Long commentId) {
        if (userId == null) throw new RuntimeException("Kullanıcı bilgisi eksik.");
        if (commentId == null) throw new RuntimeException("Yorum bilgisi eksik.");

        VideoComment comment = videoCommentRepository.findById(commentId)
                .orElseThrow(() -> new NotFoundException("Yorum bulunamadı."));

        if (!userId.equals(comment.getUserId())) {
            throw new ForbiddenException("Bu işlem için yetkiniz yok.");
        }

        commentRemovalService.remove(List.of(commentId));
    }
}
