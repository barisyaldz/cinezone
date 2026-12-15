package com.justwatch.api.service;

import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.util.Mp4Duration;
import org.springframework.stereotype.Service;

import java.util.OptionalLong;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bir filmin gerçek süresi (saniye). Tarayıcının bildirdiği süreye güvenilmez; süre
 * sunucudaki video dosyasının kendisinden okunur. Dosya yoksa veritabanındaki
 * durationMinutes kullanılır. Okunan süre bellekte tutulur ve durationMinutes boşsa
 * oraya da yazılır (arayüz ve "film izlendi" kuralı da faydalansın).
 */
@Service
public class VideoDurationService {

    private final VideoRepository videoRepository;
    private final MediaStorage mediaStorage;
    private final ConcurrentHashMap<Long, Long> cache = new ConcurrentHashMap<>();

    public VideoDurationService(VideoRepository videoRepository, MediaStorage mediaStorage) {
        this.videoRepository = videoRepository;
        this.mediaStorage = mediaStorage;
    }

    public OptionalLong seconds(Video v) {
        Long cached = cache.get(v.getId());
        if (cached != null) return OptionalLong.of(cached);

        OptionalLong fromFile = readFile(v.getLocalVideoPath());
        if (fromFile.isPresent()) {
            long sec = fromFile.getAsLong();
            cache.put(v.getId(), sec);
            if (v.getDurationMinutes() == null) {
                v.setDurationMinutes((int) Math.max(1, Math.round(sec / 60.0)));
                videoRepository.save(v);
            }
            return fromFile;
        }
        if (v.getDurationMinutes() != null && v.getDurationMinutes() > 0) {
            return OptionalLong.of(v.getDurationMinutes() * 60L);
        }
        return OptionalLong.empty();
    }

    OptionalLong readFile(String localPath) {
        return mediaStorage.find(localPath).map(Mp4Duration::seconds).orElseGet(OptionalLong::empty);
    }
}
