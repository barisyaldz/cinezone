package com.justwatch.api.controller;

import com.justwatch.api.dto.MeLibraryResponseDto;
import com.justwatch.api.dto.VideoCardResponseDto;
import com.justwatch.api.mapper.VideoMapper;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.VideoProgress;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.VideoProgressService;
import com.justwatch.api.service.WatchHistoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/me")
public class MeVideoProgressController {

    private final VideoProgressService videoProgressService;
    private final CurrentUserService currentUserService;
    private final WatchHistoryService watchHistoryService;
    private final VideoRepository videoRepository;

    public MeVideoProgressController(VideoProgressService videoProgressService,
                                     CurrentUserService currentUserService,
                                     WatchHistoryService watchHistoryService,
                                     VideoRepository videoRepository) {
        this.videoProgressService = videoProgressService;
        this.currentUserService = currentUserService;
        this.watchHistoryService = watchHistoryService;
        this.videoRepository = videoRepository;
    }

    @PutMapping("/progress/{videoId}")
    public ResponseEntity<VideoProgress> saveProgress(
            @PathVariable Long videoId,
            @Valid @RequestBody SaveProgressRequest request
    ) {
        Long userId = currentUserService.getCurrentUserId();
        VideoProgress saved = videoProgressService.saveProgress(
                userId,
                videoId,
                request.getPositionSeconds(),
                request.getDurationSeconds()
        );
        try {
            watchHistoryService.record(userId, videoId);
        } catch (Exception ignored) {
        }
        return ResponseEntity.ok(saved);
    }

    @GetMapping("/continue-watching")
    public ResponseEntity<List<MeLibraryResponseDto.ContinueWatchingItemDto>> continueWatching() {
        Long userId = currentUserService.getCurrentUserId();
        List<VideoProgress> progressList = videoProgressService.getContinueWatching(userId);

        List<Long> videoIds = progressList.stream()
                .filter(p -> p != null && p.getVideoId() != null)
                .map(VideoProgress::getVideoId)
                .collect(Collectors.toList());

        Map<Long, Video> videoById = new HashMap<>();
        for (Video v : videoRepository.findAllById(videoIds)) {
            if (v != null) videoById.put(v.getId(), v);
        }

        List<MeLibraryResponseDto.ContinueWatchingItemDto> result = new ArrayList<>();
        for (VideoProgress p : progressList) {
            if (p == null || p.getVideoId() == null) continue;
            Video v = videoById.get(p.getVideoId());
            if (v == null) continue;
            VideoCardResponseDto card = VideoMapper.toCard(v);
            result.add(new MeLibraryResponseDto.ContinueWatchingItemDto(
                    card, p.getPositionSeconds(), p.getDurationSeconds(), p.getUpdatedAt()));
        }

        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/progress/{videoId}")
    public ResponseEntity<Void> clearProgress(@PathVariable Long videoId) {
        Long userId = currentUserService.getCurrentUserId();
        videoProgressService.clearProgress(userId, videoId);
        return ResponseEntity.noContent().build();
    }

    public static class SaveProgressRequest {

        @NotNull(message = "İzleme konumu zorunludur.")
        @Min(value = 0, message = "İzleme konumu negatif olamaz.")
        private Long positionSeconds;

        @NotNull(message = "Süre zorunludur.")
        @Min(value = 1, message = "Süre en az 1 saniye olmalıdır.")
        private Long durationSeconds;

        public Long getPositionSeconds() {
            return positionSeconds;
        }

        public void setPositionSeconds(Long positionSeconds) {
            this.positionSeconds = positionSeconds;
        }

        public Long getDurationSeconds() {
            return durationSeconds;
        }

        public void setDurationSeconds(Long durationSeconds) {
            this.durationSeconds = durationSeconds;
        }
    }
}