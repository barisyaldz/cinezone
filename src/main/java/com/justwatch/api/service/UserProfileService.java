package com.justwatch.api.service;

import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.dto.MustWatchItemDto;
import com.justwatch.api.dto.UserProfileDto;
import com.justwatch.api.model.User;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.VideoRating;
import com.justwatch.api.repository.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class UserProfileService {

    private static final String TMDB_W500 = "https://image.tmdb.org/t/p/w500";
    private static final int RECENT_RATING_LIMIT = 12;

    private final UserRepository userRepository;
    private final VideoRatingRepository videoRatingRepository;
    private final VideoCommentRepository videoCommentRepository;
    private final VideoLikeRepository videoLikeRepository;
    private final VideoRepository videoRepository;
    private final MustWatchService mustWatchService;

    public UserProfileService(UserRepository userRepository,
                              VideoRatingRepository videoRatingRepository,
                              VideoCommentRepository videoCommentRepository,
                              VideoLikeRepository videoLikeRepository,
                              VideoRepository videoRepository,
                              MustWatchService mustWatchService) {
        this.userRepository = userRepository;
        this.videoRatingRepository = videoRatingRepository;
        this.videoCommentRepository = videoCommentRepository;
        this.videoLikeRepository = videoLikeRepository;
        this.videoRepository = videoRepository;
        this.mustWatchService = mustWatchService;
    }

    /**
     * Sorgu sayısı kullanıcının puan/beğeni sayısından bağımsız olarak sabittir:
     * kullanıcı + 3 sayım + son 12 puan + o puanların videoları (+ mutlaka izle listesi).
     *
     * Önceden: tüm puanlar ve tüm beğeniler satır satır belleğe alınıyor,
     * ardından her puan için ayrı bir findById atılıyordu (1 + 12 sorgu).
     */
    public UserProfileDto getPublicProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."));

        // Sayımlar DB'de yapılır; satırlar çekilmez.
        long ratingCount  = videoRatingRepository.countByUserId(userId);
        long commentCount = videoCommentRepository.countByUserId(userId);
        long likeCount    = videoLikeRepository.countByUserId(userId);

        String title = computeTitle(user, ratingCount, commentCount, likeCount);

        List<UserProfileDto.RecentRatingDto> recentRatings = buildRecentRatings(userId);

        List<MustWatchItemDto> mustWatchList = mustWatchService.getUserList(userId);

        return new UserProfileDto(user.getId(), user.getDisplayName(), title,
                user.getCreatedAt(), ratingCount, commentCount, likeCount,
                recentRatings, mustWatchList);
    }

    /** Son 12 puan DB'de limitlenir, videoları tek WHERE id IN (...) sorgusuyla gelir. */
    private List<UserProfileDto.RecentRatingDto> buildRecentRatings(Long userId) {
        List<VideoRating> ratings = videoRatingRepository.findByUserIdOrderByUpdatedAtDesc(
                userId, PageRequest.of(0, RECENT_RATING_LIMIT));
        if (ratings.isEmpty()) {
            return List.of();
        }

        Set<Long> videoIds = new LinkedHashSet<>();
        for (VideoRating r : ratings) {
            if (r.getVideoId() != null) videoIds.add(r.getVideoId());
        }

        Map<Long, Video> videoById = new HashMap<>();
        if (!videoIds.isEmpty()) {
            for (Video v : videoRepository.findAllById(videoIds)) {
                if (v != null && v.getId() != null) videoById.put(v.getId(), v);
            }
        }

        List<UserProfileDto.RecentRatingDto> out = new ArrayList<>();
        for (VideoRating r : ratings) {
            Video v = videoById.get(r.getVideoId());
            if (v == null) continue;

            String posterUrl = (v.getPosterPath() != null && !v.getPosterPath().isBlank())
                    ? TMDB_W500 + v.getPosterPath() : null;
            out.add(new UserProfileDto.RecentRatingDto(v.getId(), v.getTitle(), posterUrl, r.getRating()));
        }
        return out;
    }

    private String computeTitle(User user, long ratingCount, long commentCount, long likeCount) {
        if ("SUPERADMIN".equals(user.getRole())) return "Site Yöneticisi";
        if ("ADMIN".equals(user.getRole())) return "Admin";
        long total = ratingCount + commentCount + likeCount;
        if (total == 0) return "Yeni Üye";
        if (total <= 10) return "Meraklı İzleyici";
        if (total <= 30) return "Film Sevdalısı";
        if (total <= 75) return "Film Tutkunu";
        if (total <= 150) return "Sinema Gurmesi";
        return "Efsane İzleyici";
    }
}
