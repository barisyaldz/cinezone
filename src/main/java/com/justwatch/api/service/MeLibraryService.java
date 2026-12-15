package com.justwatch.api.service;

import com.justwatch.api.dto.MeLibraryResponseDto;
import com.justwatch.api.dto.VideoCardResponseDto;
import com.justwatch.api.dto.WatchHistoryItemDto;
import com.justwatch.api.mapper.VideoMapper;
import com.justwatch.api.model.*;
import com.justwatch.api.repository.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class MeLibraryService {

    private static final int MAX_ITEMS = 20;
    private static final Pageable TOP_ITEMS = PageRequest.of(0, MAX_ITEMS);

    private final WatchlistRepository watchlistRepository;
    private final VideoLikeRepository videoLikeRepository;
    private final VideoRatingRepository videoRatingRepository;
    private final VideoProgressRepository videoProgressRepository;
    private final WatchHistoryRepository watchHistoryRepository;
    private final VideoRepository videoRepository;

    public MeLibraryService(WatchlistRepository watchlistRepository,
                            VideoLikeRepository videoLikeRepository,
                            VideoRatingRepository videoRatingRepository,
                            VideoProgressRepository videoProgressRepository,
                            WatchHistoryRepository watchHistoryRepository,
                            VideoRepository videoRepository) {
        this.watchlistRepository = watchlistRepository;
        this.videoLikeRepository = videoLikeRepository;
        this.videoRatingRepository = videoRatingRepository;
        this.videoProgressRepository = videoProgressRepository;
        this.watchHistoryRepository = watchHistoryRepository;
        this.videoRepository = videoRepository;
    }

    /**
     * Her bölüm için en fazla MAX_ITEMS satır DB'de limitlenerek çekilir.
     * Önceden beş tablonun da kullanıcıya ait TÜM satırları belleğe alınıp
     * sonra Java tarafında ilk 20'ye kırpılıyordu.
     */
    public MeLibraryResponseDto getLibrary(Long userId) {
        MeLibraryResponseDto dto = new MeLibraryResponseDto();

        // Watchlist
        List<WatchlistItem> watchlistItems = watchlistRepository.findByUserIdOrderByCreatedAtDesc(userId, TOP_ITEMS);
        dto.setWatchlist(loadCards(watchlistItems.stream()
                .map(WatchlistItem::getVideoId).collect(Collectors.toList())));

        // Liked -- sadece videoId kolonu çekilir, beğeni satırları değil.
        dto.setLiked(loadCards(videoLikeRepository.findVideoIdsByUserId(userId, TOP_ITEMS)));

        // Rated
        List<VideoRating> ratings = videoRatingRepository.findByUserIdOrderByUpdatedAtDesc(userId, TOP_ITEMS);
        Map<Long, Video> ratedVideos = loadVideoMap(idsOf(ratings, VideoRating::getVideoId));
        List<MeLibraryResponseDto.RatedVideoDto> ratedDtos = new ArrayList<>();
        for (VideoRating r : ratings) {
            Video v = ratedVideos.get(r.getVideoId());
            if (v != null) {
                ratedDtos.add(new MeLibraryResponseDto.RatedVideoDto(VideoMapper.toCard(v), r.getRating()));
            }
        }
        dto.setRated(ratedDtos);

        // Continue Watching
        List<VideoProgress> progressList = videoProgressRepository.findByUserIdOrderByUpdatedAtDesc(userId, TOP_ITEMS);
        Map<Long, Video> progressVideos = loadVideoMap(idsOf(progressList, VideoProgress::getVideoId));
        List<MeLibraryResponseDto.ContinueWatchingItemDto> cwDtos = new ArrayList<>();
        for (VideoProgress p : progressList) {
            Video v = progressVideos.get(p.getVideoId());
            if (v != null) {
                cwDtos.add(new MeLibraryResponseDto.ContinueWatchingItemDto(
                        VideoMapper.toCard(v), p.getPositionSeconds(), p.getDurationSeconds(), p.getUpdatedAt()));
            }
        }
        dto.setContinueWatching(cwDtos);

        // Watch History
        List<WatchHistory> history = watchHistoryRepository
                .findByUserIdOrderByWatchedAtDesc(userId, TOP_ITEMS).getContent();
        Map<Long, Video> historyVideos = loadVideoMap(idsOf(history, WatchHistory::getVideoId));
        List<WatchHistoryItemDto> historyDtos = new ArrayList<>();
        for (WatchHistory h : history) {
            Video v = historyVideos.get(h.getVideoId());
            if (v != null) {
                historyDtos.add(new WatchHistoryItemDto(VideoMapper.toCard(v), h.getWatchedAt()));
            }
        }
        dto.setWatchHistory(historyDtos);

        return dto;
    }

    private List<VideoCardResponseDto> loadCards(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return videoRepository.findAllById(ids).stream()
                .filter(Objects::nonNull)
                .map(VideoMapper::toCard)
                .collect(Collectors.toList());
    }

    private Map<Long, Video> loadVideoMap(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        Map<Long, Video> map = new HashMap<>();
        for (Video v : videoRepository.findAllById(ids)) {
            if (v != null) map.put(v.getId(), v);
        }
        return map;
    }

    private static <T> Set<Long> idsOf(List<T> rows, java.util.function.Function<T, Long> extractor) {
        Set<Long> ids = new LinkedHashSet<>();
        for (T row : rows) {
            Long id = extractor.apply(row);
            if (id != null) ids.add(id);
        }
        return ids;
    }
}
