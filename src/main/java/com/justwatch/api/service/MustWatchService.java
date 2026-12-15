package com.justwatch.api.service;

import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.dto.MustWatchItemDto;
import com.justwatch.api.model.MustWatch;
import com.justwatch.api.model.Video;
import com.justwatch.api.repository.MustWatchRepository;
import com.justwatch.api.repository.VideoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class MustWatchService {

    private static final String TMDB_W500 = "https://image.tmdb.org/t/p/w500";

    private final MustWatchRepository mustWatchRepository;
    private final VideoRepository videoRepository;
    private final WatchGateService watchGateService;

    public MustWatchService(MustWatchRepository mustWatchRepository, VideoRepository videoRepository,
                            WatchGateService watchGateService) {
        this.mustWatchRepository = mustWatchRepository;
        this.videoRepository = videoRepository;
        this.watchGateService = watchGateService;
    }

    public List<MustWatchItemDto> getUserList(Long userId) {
        List<MustWatch> items = mustWatchRepository.findByUserIdOrderByCreatedAtDesc(userId);
        if (items.isEmpty()) return List.of();

        Set<Long> videoIds = items.stream().map(MustWatch::getVideoId).collect(Collectors.toSet());
        Map<Long, Video> videoMap = videoRepository.findAllById(videoIds).stream()
                .collect(Collectors.toMap(Video::getId, v -> v));

        return items.stream().map(m -> {
            Video v = videoMap.get(m.getVideoId());
            String posterUrl = (v != null && v.getPosterPath() != null)
                    ? TMDB_W500 + v.getPosterPath() : null;
            return new MustWatchItemDto(m.getVideoId(),
                    v != null ? v.getTitle() : "Silinmiş Video",
                    posterUrl,
                    m.getCreatedAt());
        }).collect(Collectors.toList());
    }

    public boolean isInMustWatch(Long userId, Long videoId) {
        return mustWatchRepository.existsByUserIdAndVideoId(userId, videoId);
    }

    @Transactional
    public void add(Long userId, Long videoId) {
        if (mustWatchRepository.existsByUserIdAndVideoId(userId, videoId)) return;
        videoRepository.findById(videoId)
                .orElseThrow(() -> new NotFoundException("Film bulunamadı."));
        // Başkalarına "mutlaka izle" demek için filmin en az %75'i gerçekten izlenmiş olmalı.
        watchGateService.requireMustWatch(userId, videoId);
        MustWatch mw = new MustWatch();
        mw.setUserId(userId);
        mw.setVideoId(videoId);
        mustWatchRepository.save(mw);
    }

    @Transactional
    public void remove(Long userId, Long videoId) {
        mustWatchRepository.deleteByUserIdAndVideoId(userId, videoId);
    }
}
