package com.justwatch.api.controller;

import com.justwatch.api.dto.VideoCommentResponseDto;
import com.justwatch.api.dto.VideoDetailResponseDto;
import com.justwatch.api.dto.VideoFullDetailResponseDto;
import com.justwatch.api.model.User;
import com.justwatch.api.model.VideoComment;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.VideoCommentRepository;
import com.justwatch.api.service.VideoDetailService;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/videos")
public class VideoDetailController {

    private final VideoDetailService videoDetailService;
    private final VideoCommentRepository videoCommentRepository;
    private final UserRepository userRepository;
    private final com.justwatch.api.service.VideoExtraService videoExtraService;

    public VideoDetailController(VideoDetailService videoDetailService,
                                 VideoCommentRepository videoCommentRepository,
                                 UserRepository userRepository,
                                 com.justwatch.api.service.VideoExtraService videoExtraService) {
        this.videoDetailService = videoDetailService;
        this.videoCommentRepository = videoCommentRepository;
        this.userRepository = userRepository;
        this.videoExtraService = videoExtraService;
    }

    @GetMapping("/{videoId}/full-detail")
    public ResponseEntity<VideoFullDetailResponseDto> fullDetail(@PathVariable Long videoId) {
        VideoDetailResponseDto detail = videoDetailService.getDetail(videoId);

        List<VideoComment> comments = videoCommentRepository
                .findByVideoIdOrderByCreatedAtDesc(videoId, PageRequest.of(0, 5))
                .getContent();

        Map<Long, String> displayNames = resolveDisplayNames(comments);

        List<VideoCommentResponseDto> recentComments = new ArrayList<>();
        for (VideoComment c : comments) {
            recentComments.add(new VideoCommentResponseDto(
                    c.getId(),
                    c.getUserId(),
                    displayNames.getOrDefault(c.getUserId(), null),
                    null,
                    c.getComment(),
                    c.getParentId(),
                    c.getIsEdited(),
                    c.getUpdatedAt(),
                    c.getCreatedAt(),
                    0L,
                    0L,
                    false
            ).withSpoiler(c.isSpoiler()));
        }

        return ResponseEntity.ok(new VideoFullDetailResponseDto(detail, recentComments));
    }

    /** Yönetmen, oyuncular, yaş sınırı, diğer adlar. Ayrı uç: TMDB'yi beklemek film sayfasını geciktirmesin. */
    @GetMapping("/{videoId}/extras")
    public com.justwatch.api.service.VideoExtraService.ExtrasDto extras(@PathVariable Long videoId) {
        return videoExtraService.get(videoId);
    }

    private Map<Long, String> resolveDisplayNames(List<VideoComment> comments) {
        Set<Long> userIds = new LinkedHashSet<>();
        for (VideoComment c : comments) {
            if (c != null && c.getUserId() != null) userIds.add(c.getUserId());
        }
        Map<Long, String> out = new HashMap<>();
        if (userIds.isEmpty()) return out;
        for (User u : userRepository.findAllById(userIds)) {
            if (u != null && u.getId() != null) {
                String name = u.getDisplayName();
                out.put(u.getId(), name != null && !name.isBlank() ? name : u.getEmail());
            }
        }
        return out;
    }
}
