package com.justwatch.api.service;

import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;
import static com.justwatch.api.service.AuditService.change;
import static com.justwatch.api.service.AuditService.detail;

import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.dto.RatingDto;
import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;


@Service
public class VideoService {


    private final VideoRepository videoRepository;
    private final com.justwatch.api.repository.VideoExtraRepository videoExtraRepository;
    private final AuditService auditService;

    public VideoService(VideoRepository videoRepository,
                        AuditService auditService,
                        com.justwatch.api.repository.VideoExtraRepository videoExtraRepository) {
        this.videoRepository = videoRepository;
        this.auditService = auditService;
        this.videoExtraRepository = videoExtraRepository;
    }


    public Video getVideoById(Long id) {
        requireId(id, "Video");
        return videoRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Film bulunamadı."));
    }
           //ekle
    @Transactional
    public Video addVideo(Video video) {
        requirePayload(video, "Video");
        Video saved = videoRepository.save(video);
        auditService.record(AuditAction.VIDEO_CREATE, AuditTarget.video(saved), detail("Tür", saved.getGenre()),
                detail("Çıkış tarihi", saved.getReleaseDate()), detail("Yerel dosya", saved.getLocalVideoPath()));
        return saved;
        //gücelle
    }

    @Transactional
    public Video updateVideo(Long id, Video video) {
        requireId(id, "Video");
        requirePayload(video, "Video");

        Video existing = videoRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Film bulunamadı."));

        String[] changes = {
                change("Ad", existing.getTitle(), video.getTitle()),
                change("Tür", existing.getGenre(), video.getGenre()),
                change("Puan", existing.getRating(), video.getRating()),
                change("Çıkış tarihi", existing.getReleaseDate(), video.getReleaseDate()),
                change("Açıklama", existing.getDescription(), video.getDescription())};
        auditService.record(AuditAction.VIDEO_UPDATE, AuditTarget.video(existing), changes);

        existing.setTitle(video.getTitle());
        existing.setDescription(video.getDescription());
        existing.setGenre(video.getGenre());
        existing.setRating(video.getRating());
        existing.setReleaseDate(video.getReleaseDate());

        return videoRepository.save(existing);
    }

    //sil
    @Transactional
    public void deleteVideo(Long id) {
        requireId(id, "Video");
        videoRepository.findById(id).ifPresent(v -> auditService.record(AuditAction.VIDEO_DELETE, AuditTarget.video(v),
                detail("Tür", v.getGenre()), detail("Çıkış tarihi", v.getReleaseDate()), detail("TMDB no", v.getTmdbId())));
        videoExtraRepository.deleteById(id);
        videoRepository.deleteById(id);
    }


    @Transactional
    public Video addRating(Long videoId, RatingDto ratingDto) {
        requireId(videoId, "Video");
        requirePayload(ratingDto, "Rating");

        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new NotFoundException("Film bulunamadı."));

        Double rating = ratingDto.getRating() == null ? null : ratingDto.getRating().doubleValue();
        video.setRating(rating);

        return videoRepository.save(video);
    }


    // Yorum ekleme VideoCommentService'te: izleme şartı, film başına sınır ve kalite
    // kontrolü orada uygulanır. Buradaki eski, hiçbir yerden çağrılmayan yorum yolu
    // bu kuralları atladığı için kaldırıldı.

    private static void requireId(Long id, String name) {
        if (id == null) {
            throw new RuntimeException(name + " id is required");
        }
    }

    private static void requirePayload(Object payload, String name) {
        if (payload == null) {
            throw new RuntimeException(name + " payload is required");
        }
    }
}
