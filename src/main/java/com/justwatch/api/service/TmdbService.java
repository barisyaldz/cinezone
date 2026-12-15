package com.justwatch.api.service;

import java.util.LinkedHashMap;
import java.util.Map;
import com.justwatch.api.exception.NotFoundException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Service
public class TmdbService {

    @Value("${tmdb.api-key}")
    private String apiKey;

    @Value("${tmdb.base-url}")
    private String baseUrl;

    private final RestTemplate restTemplate;
    private final VideoRepository videoRepository;
    private final ObjectMapper objectMapper;

    public TmdbService(VideoRepository videoRepository, ObjectMapper objectMapper) {
        this.restTemplate = new RestTemplate();
        this.videoRepository = videoRepository;
        this.objectMapper = objectMapper;
    }

    public String searchMovie(String query, int page) {
        String safeQuery = query == null ? "" : query.trim();

        String url = UriComponentsBuilder
                .fromHttpUrl(baseUrl + "/search/movie")
                .queryParam("api_key", apiKey)
                .queryParam("query", safeQuery)
                .queryParam("page", page)
                .queryParam("language", "en-US")
                .build()
                .toUriString();

        return restTemplate.getForObject(url, String.class);
    }

    public String getMovieDetails(Long movieId) {
        String url = UriComponentsBuilder
                .fromHttpUrl(baseUrl + "/movie/" + movieId)
                .queryParam("api_key", apiKey)
                .queryParam("language", "en-US")
                .build()
                .toUriString();

        return restTemplate.getForObject(url, String.class);
    }

    public String getMovieVideos(Long movieId) {
        String url = UriComponentsBuilder
                .fromHttpUrl(baseUrl + "/movie/" + movieId + "/videos")
                .queryParam("api_key", apiKey)
                .queryParam("language", "en-US")
                .build()
                .toUriString();

        return restTemplate.getForObject(url, String.class);
    }

    public String getPopularMovies(int page) {
        String url = UriComponentsBuilder
                .fromHttpUrl(baseUrl + "/movie/popular")
                .queryParam("api_key", apiKey)
                .queryParam("page", page)
                .queryParam("language", "en-US")
                .build()
                .toUriString();

        return restTemplate.getForObject(url, String.class);
    }

    public String getTopRatedMovies(int page) {
        String url = UriComponentsBuilder
                .fromHttpUrl(baseUrl + "/movie/top_rated")
                .queryParam("api_key", apiKey)
                .queryParam("page", page)
                .queryParam("language", "en-US")
                .build()
                .toUriString();

        return restTemplate.getForObject(url, String.class);
    }

    public String discoverMoviesByGenre(Long genreId, int page) {
        String url = UriComponentsBuilder
                .fromHttpUrl(baseUrl + "/discover/movie")
                .queryParam("api_key", apiKey)
                .queryParam("with_genres", genreId)
                .queryParam("page", page)
                .queryParam("language", "en-US")
                .queryParam("sort_by", "popularity.desc")
                .build()
                .toUriString();

        return restTemplate.getForObject(url, String.class);
    }

    public List<Video> importMoviesByQuery(String query, int limit, int page) {
        try {
            String searchJson = searchMovie(query, page);
            return importMoviesFromListJson(searchJson, limit);
        } catch (Exception e) {
            throw new RuntimeException("Toplu içe aktarma başarısız: " + e.getMessage(), e);
        }
    }

    public List<Video> importPopularMovies(int limit, int page) {
        try {
            String popularJson = getPopularMovies(page);
            return importMoviesFromListJson(popularJson, limit);
        } catch (Exception e) {
            throw new RuntimeException("Popüler filmler içe aktarılamadı: " + e.getMessage(), e);
        }
    }

    public List<Video> importTopRatedMovies(int limit, int page) {
        try {
            String topRatedJson = getTopRatedMovies(page);
            return importMoviesFromListJson(topRatedJson, limit);
        } catch (Exception e) {
            throw new RuntimeException("En yüksek puanlılar içe aktarılamadı: " + e.getMessage(), e);
        }
    }

    public List<Video> importMoviesByGenre(Long genreId, int limit, int page) {
        try {
            String discoverJson = discoverMoviesByGenre(genreId, page);
            return importMoviesFromListJson(discoverJson, limit);
        } catch (Exception e) {
            throw new RuntimeException("Türe göre içe aktarma başarısız: " + e.getMessage(), e);
        }
    }

    public List<Video> importPopularMoviesBulk(int limit, int pages) {
        try {
            List<Video> allSaved = new ArrayList<>();

            for (int page = 1; page <= pages; page++) {
                List<Video> pageVideos = importPopularMovies(limit, page);
                allSaved.addAll(pageVideos);
            }

            return allSaved;
        } catch (Exception e) {
            throw new RuntimeException("Popüler toplu içe aktarma başarısız: " + e.getMessage(), e);
        }
    }

    public List<Video> importTopRatedMoviesBulk(int limit, int pages) {
        try {
            List<Video> allSaved = new ArrayList<>();

            for (int page = 1; page <= pages; page++) {
                List<Video> pageVideos = importTopRatedMovies(limit, page);
                allSaved.addAll(pageVideos);
            }

            return allSaved;
        } catch (Exception e) {
            throw new RuntimeException("En yüksek puanlı toplu içe aktarma başarısız: " + e.getMessage(), e);
        }
    }

    public List<Video> importMoviesByGenreBulk(Long genreId, int limit, int pages) {
        try {
            List<Video> allSaved = new ArrayList<>();

            for (int page = 1; page <= pages; page++) {
                List<Video> pageVideos = importMoviesByGenre(genreId, limit, page);
                allSaved.addAll(pageVideos);
            }

            return allSaved;
        } catch (Exception e) {
            throw new RuntimeException("Türe göre toplu içe aktarma başarısız: " + e.getMessage(), e);
        }
    }

    public Map<Long, Long> findExisting(List<Long> tmdbIds) {
        Map<Long, Long> out = new LinkedHashMap<>();
        if (tmdbIds.isEmpty()) return out;
        for (Object[] row : videoRepository.findIdsByTmdbIdIn(tmdbIds)) out.put((Long) row[0], (Long) row[1]);
        return out;
    }

    public Video importMovie(Long movieId) {
        try {
            String detailsJson = getMovieDetails(movieId);
            String videosJson = getMovieVideos(movieId);

            JsonNode detailsNode = objectMapper.readTree(detailsJson);
            JsonNode videosNode = objectMapper.readTree(videosJson);

            String title = clean(text(detailsNode, "title"));
            if (title == null) {
                throw new NotFoundException("TMDB'de bu başlık bulunamadı.");
            }

            String description = clean(text(detailsNode, "overview"));

            Double rating = detailsNode.hasNonNull("vote_average")
                    ? detailsNode.get("vote_average").asDouble()
                    : null;

            LocalDate releaseDate = parseDate(text(detailsNode, "release_date"));
            String genre = extractGenres(detailsNode.get("genres"));
            String youtubeTrailerId = extractYoutubeTrailerKey(videosNode.get("results"));

            Long tmdbId = detailsNode.has("id") ? detailsNode.get("id").asLong() : null;
            String posterPath = clean(text(detailsNode, "poster_path"));
            String backdropPath = clean(text(detailsNode, "backdrop_path"));

            Video video = tmdbId != null ? videoRepository.findByTmdbId(tmdbId) : null;

            if (video == null) {
                video = videoRepository.findByTitleIgnoreCaseAndReleaseDate(title, releaseDate);
            }

            if (video == null) {
                video = new Video();
            }

            video.setTmdbId(tmdbId);
            video.setTitle(title);
            video.setDescription(description);
            video.setGenre(genre);
            video.setRating(rating);
            video.setReleaseDate(releaseDate);
            video.setPosterPath(posterPath);
            video.setBackdropPath(backdropPath);

            if (youtubeTrailerId != null && !youtubeTrailerId.isBlank()) {
                video.setYoutubeTrailerId(youtubeTrailerId);
            }

            // TMDB süreyi bilmiyorsa 0 döndürür; o durumda eldeki süre korunur.
            int runtime = detailsNode.path("runtime").asInt(0);
            if (runtime > 0) {
                video.setDurationMinutes(runtime);
            }

            return videoRepository.save(video);

        } catch (Exception e) {
            throw new RuntimeException("TMDB içe aktarma başarısız: " + e.getMessage(), e);
        }
    }

    private List<Video> importMoviesFromListJson(String json, int limit) throws Exception {
        JsonNode root = objectMapper.readTree(json);
        JsonNode results = root.get("results");

        List<Video> saved = new ArrayList<>();
        if (results == null || !results.isArray()) {
            return saved;
        }

        int count = 0;
        for (JsonNode node : results) {
            if (count >= limit) {
                break;
            }

            if (!node.hasNonNull("id")) {
                continue;
            }

            Long movieId = node.get("id").asLong();
            Video video = importMovie(movieId);

            if (video != null) {
                saved.add(video);
                count++;
            }
        }

        return saved;
    }

    private String extractGenres(JsonNode genresNode) {
        if (genresNode == null || !genresNode.isArray()) {
            return null;
        }

        StringBuilder sb = new StringBuilder();

        for (JsonNode genreNode : genresNode) {
            String name = clean(text(genreNode, "name"));
            if (name != null) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(name);
            }
        }

        return sb.isEmpty() ? null : sb.toString();
    }

    private String extractYoutubeTrailerKey(JsonNode resultsNode) {
        if (resultsNode == null || !resultsNode.isArray()) {
            return null;
        }

        for (JsonNode node : resultsNode) {
            String site = clean(text(node, "site"));
            String type = clean(text(node, "type"));
            boolean official = node.has("official") && node.get("official").asBoolean();

            if ("YouTube".equalsIgnoreCase(site)
                    && "Trailer".equalsIgnoreCase(type)
                    && official) {
                return clean(text(node, "key"));
            }
        }

        for (JsonNode node : resultsNode) {
            String site = clean(text(node, "site"));
            String type = clean(text(node, "type"));

            if ("YouTube".equalsIgnoreCase(site)
                    && "Trailer".equalsIgnoreCase(type)) {
                return clean(text(node, "key"));
            }
        }

        return null;
    }

    private LocalDate parseDate(String value) {
        String cleaned = clean(value);
        if (cleaned == null) {
            return null;
        }

        try {
            return LocalDate.parse(cleaned);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }

    private String text(JsonNode node, String field) {
        if (node == null || !node.has(field) || node.get(field).isNull()) {
            return null;
        }
        return node.get(field).asText();
    }
}