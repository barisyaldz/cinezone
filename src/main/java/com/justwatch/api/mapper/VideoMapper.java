package com.justwatch.api.mapper;

import com.justwatch.api.dto.VideoCardResponseDto;
import com.justwatch.api.dto.VideoRequestDto;
import com.justwatch.api.dto.VideoResponseDto;
import com.justwatch.api.model.Video;

import java.time.Instant;

public final class VideoMapper {

    private static final String YOUTUBE_EMBED_PREFIX = "https://www.youtube.com/embed/";
    private static final String TMDB_IMAGE_W500 = "https://image.tmdb.org/t/p/w500";
    /** Kartlar en çok ~220 px genişlikte çizilir. */
    private static final String TMDB_IMAGE_CARD = "https://image.tmdb.org/t/p/w342";
    private static final String TMDB_IMAGE_BACKDROP = "https://image.tmdb.org/t/p/w1280";
    private static final String MEDIA_STREAM_PREFIX = "/api/media/stream/";

    private VideoMapper() {
    }

    public static Video toEntity(VideoRequestDto dto) {
        if (dto == null) {
            return null;
        }

        Video v = new Video();
        applyMutableFields(v, dto);

        if (v.getCreatedAt() == null) {
            v.setCreatedAt(Instant.now());
        }

        return v;
    }

    public static void updateEntity(Video target, VideoRequestDto dto) {
        if (target == null || dto == null) {
            return;
        }

        applyMutableFields(target, dto);
    }

    public static VideoResponseDto toResponse(Video v) {
        if (v == null) {
            return null;
        }

        VideoResponseDto r = new VideoResponseDto();

        r.setId(v.getId());
        r.setTmdbId(v.getTmdbId());

        r.setTitle(v.getTitle());
        r.setDescription(v.getDescription());
        r.setGenre(v.getGenre());
        r.setRating(v.getRating());
        r.setReleaseDate(v.getReleaseDate());

        r.setYoutubeTrailerId(v.getYoutubeTrailerId());
        r.setPlayUrl(buildPlayUrl(v.getYoutubeTrailerId()));

        r.setPosterUrl(buildPosterUrl(v.getPosterPath()));
        r.setBackdropUrl(buildBackdropUrl(v.getBackdropPath()));

        r.setCreatedAt(v.getCreatedAt());

        return r;
    }

    public static VideoCardResponseDto toCard(Video v) {
        if (v == null) {
            return null;
        }

        VideoCardResponseDto dto = new VideoCardResponseDto(
                v.getId(),
                v.getTitle(),
                v.getDescription(),
                v.getGenre(),
                v.getRating(),
                v.getReleaseDate(),
                v.getYoutubeTrailerId(),
                buildPlayUrl(v.getYoutubeTrailerId()),
                v.getPosterPath() == null || v.getPosterPath().isBlank() ? null : TMDB_IMAGE_CARD + v.getPosterPath(),
                v.getCreatedAt()
        );
        dto.setLocalVideoUrl(buildLocalVideoUrl(v.getLocalVideoPath()));
        dto.setDurationMinutes(v.getDurationMinutes());
        return dto;
    }

    public static String buildLocalVideoUrl(String path) {
        if (path == null || path.isBlank()) return null;
        try {
            return MEDIA_STREAM_PREFIX + java.net.URLEncoder.encode(path, java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20");
        } catch (Exception e) {
            return null;
        }
    }

    private static void applyMutableFields(Video v, VideoRequestDto dto) {
        v.setTitle(dto.getTitle());
        v.setDescription(dto.getDescription());
        v.setGenre(dto.getGenre());
        v.setRating(dto.getRating());
        v.setReleaseDate(dto.getReleaseDate());
        if (dto.getLocalVideoPath() != null) {
            v.setLocalVideoPath(dto.getLocalVideoPath());
        }
        if (dto.getDurationMinutes() != null) {
            v.setDurationMinutes(dto.getDurationMinutes());
        }
    }

    private static String buildPlayUrl(String youtubeId) {
        if (youtubeId == null || youtubeId.isBlank()) {
            return null;
        }
        return YOUTUBE_EMBED_PREFIX + youtubeId;
    }

    private static String buildPosterUrl(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        return TMDB_IMAGE_W500 + path;
    }

    private static String buildBackdropUrl(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        return TMDB_IMAGE_BACKDROP + path;
    }
}