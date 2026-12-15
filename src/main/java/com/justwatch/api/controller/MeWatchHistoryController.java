package com.justwatch.api.controller;

import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.dto.WatchHistoryItemDto;
import com.justwatch.api.mapper.VideoMapper;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.WatchHistory;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.WatchHistoryService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/me/watch-history")
public class MeWatchHistoryController {

    private final WatchHistoryService watchHistoryService;
    private final CurrentUserService currentUserService;
    private final VideoRepository videoRepository;

    public MeWatchHistoryController(WatchHistoryService watchHistoryService,
                                    CurrentUserService currentUserService,
                                    VideoRepository videoRepository) {
        this.watchHistoryService = watchHistoryService;
        this.currentUserService = currentUserService;
        this.videoRepository = videoRepository;
    }

    /**
     * Sayfada kaç kayıt olursa olsun iki sorgu: geçmiş sayfası + o sayfadaki
     * videolar tek WHERE id IN (...) ile. Önceden her satır için findById atılıyordu.
     */
    @GetMapping
    public ResponseEntity<Page<WatchHistoryItemDto>> getHistory(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {
        Long userId = currentUserService.getCurrentUserId();
        Page<WatchHistory> historyPage = watchHistoryService.getHistory(userId, page, size);

        Map<Long, Video> videoById = loadVideos(historyPage.getContent());

        return ResponseEntity.ok(historyPage.map(h -> {
            Video v = videoById.get(h.getVideoId());
            return new WatchHistoryItemDto(v != null ? VideoMapper.toCard(v) : null, h.getWatchedAt());
        }));
    }

    @PostMapping("/{videoId}")
    public ResponseEntity<WatchHistoryItemDto> record(@PathVariable Long videoId) {
        Long userId = currentUserService.getCurrentUserId();

        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new NotFoundException("Film bulunamadı."));

        WatchHistory saved = watchHistoryService.record(userId, videoId);
        return ResponseEntity.ok(new WatchHistoryItemDto(VideoMapper.toCard(video), saved.getWatchedAt()));
    }

    @DeleteMapping("/{videoId}")
    public ResponseEntity<Void> deleteOne(@PathVariable Long videoId) {
        Long userId = currentUserService.getCurrentUserId();
        watchHistoryService.deleteOne(userId, videoId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteAll() {
        Long userId = currentUserService.getCurrentUserId();
        watchHistoryService.deleteAll(userId);
        return ResponseEntity.noContent().build();
    }

    private Map<Long, Video> loadVideos(List<WatchHistory> rows) {
        Set<Long> ids = new LinkedHashSet<>();
        for (WatchHistory h : rows) {
            if (h != null && h.getVideoId() != null) ids.add(h.getVideoId());
        }
        Map<Long, Video> byId = new HashMap<>();
        if (ids.isEmpty()) return byId;
        for (Video v : videoRepository.findAllById(ids)) {
            if (v != null && v.getId() != null) byId.put(v.getId(), v);
        }
        return byId;
    }
}
