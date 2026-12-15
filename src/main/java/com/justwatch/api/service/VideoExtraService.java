package com.justwatch.api.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.Video;
import com.justwatch.api.model.VideoExtra;
import com.justwatch.api.repository.VideoExtraRepository;
import com.justwatch.api.repository.VideoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Semaphore;

/**
 * Filmin yönetmeni, oyuncuları, yaş sınırı, Türkçe ve özgün adı. TMDB'den bir kez çekilir ve saklanır:
 * ya film sayfası ilk açıldığında ya da arka planda (backfill) azar azar.
 */
@Service
public class VideoExtraService {

    private static final Logger log = LoggerFactory.getLogger(VideoExtraService.class);
    private static final String PHOTO_PREFIX = "https://image.tmdb.org/t/p/w185";
    private static final int MAX_CAST = 12;
    static final int BACKFILL_BATCH = 100;

    private final VideoRepository videoRepository;
    private final VideoExtraRepository extraRepository;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    @Value("${tmdb.api-key:}")
    private String apiKey;

    @Value("${tmdb.base-url}")
    private String baseUrl;

    /** Arka planda doldurmayı kapatmak için false. */
    @Value("${app.video-extras.backfill:true}")
    private boolean backfillEnabled;

    /** Uç herkese açık: ziyaretçiler aynı anda sınırsız TMDB isteği başlatamasın. */
    private final Semaphore liveFetches = new Semaphore(4);

    @Autowired
    public VideoExtraService(VideoRepository videoRepository, VideoExtraRepository extraRepository, ObjectMapper objectMapper) {
        this(videoRepository, extraRepository, objectMapper, newRestTemplate());
    }

    VideoExtraService(VideoRepository videoRepository, VideoExtraRepository extraRepository, ObjectMapper objectMapper,
                      RestTemplate restTemplate) {
        this.videoRepository = videoRepository;
        this.extraRepository = extraRepository;
        this.objectMapper = objectMapper;
        this.restTemplate = restTemplate;
    }

    private static RestTemplate newRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        return new RestTemplate(factory);
    }

    /** Kayıt yoksa TMDB'den çeker; TMDB'ye ulaşılamıyorsa boş döner ve sonraki açılışta yeniden denenir. */
    public ExtrasDto get(Long videoId) {
        Video video = videoRepository.findById(videoId).orElseThrow(() -> new NotFoundException("Film bulunamadı."));
        VideoExtra extra = extraRepository.findById(videoId).orElse(null);
        if (extra == null && video.getTmdbId() != null && liveFetches.tryAcquire()) {
            try {
                extra = fetch(videoId, video.getTmdbId());
                video = videoRepository.findById(videoId).orElse(video); // adlar şimdi yazıldı
            } catch (RestClientException e) {
                log.warn("Film ek bilgisi alınamadı. videoId={} hata={}", videoId, e.getClass().getSimpleName());
            } finally {
                liveFetches.release();
            }
        }
        return toDto(video, extra);
    }

    @Scheduled(initialDelay = 60_000, fixedDelay = 30_000)
    void backfill() {
        if (!backfillEnabled || apiKey == null || apiKey.isBlank()) return;
        List<Object[]> missing = extraRepository.findMissing(PageRequest.of(0, BACKFILL_BATCH));
        for (Object[] row : missing) {
            try {
                fetch((Long) row[0], (Long) row[1]);
            } catch (RestClientException e) {
                // Ağ yok ya da TMDB sınırı: bu turu bırak, sonraki turda devam et.
                log.info("Film ek bilgileri duraklatıldı: {}", e.getClass().getSimpleName());
                return;
            }
        }
        if (!missing.isEmpty() && missing.size() < BACKFILL_BATCH) log.info("Film ek bilgileri tamamlandı.");
    }

    private VideoExtra fetch(Long videoId, Long tmdbId) {
        JsonNode movie;
        try {
            movie = restTemplate.getForObject(baseUrl + "/movie/{id}?api_key={key}&language=tr-TR"
                    + "&append_to_response=credits,release_dates", JsonNode.class, tmdbId, apiKey);
        } catch (HttpClientErrorException.NotFound e) {
            movie = null; // TMDB'den silinmiş film
        }
        if (movie == null) return extraRepository.save(new VideoExtra(videoId, null, null, null, Instant.now()));

        String original = text(movie, "original_title");
        videoRepository.updateTitles(videoId, cut(text(movie, "title"), 255), cut(original, 255));
        return extraRepository.save(new VideoExtra(videoId, cut(directors(movie), 500), cut(certification(movie), 20),
                castJson(movie), Instant.now()));
    }

    private static String directors(JsonNode movie) {
        List<String> names = new ArrayList<>();
        for (JsonNode person : movie.path("credits").path("crew")) {
            if ("Director".equals(person.path("job").asText())) names.add(person.path("name").asText());
        }
        return names.isEmpty() ? null : String.join(", ", names);
    }

    private String castJson(JsonNode movie) {
        List<CastRow> cast = new ArrayList<>();
        for (JsonNode person : movie.path("credits").path("cast")) {
            if (cast.size() >= MAX_CAST) break;
            cast.add(new CastRow(person.path("name").asText(), text(person, "character"), text(person, "profile_path")));
        }
        try {
            return cast.isEmpty() ? null : objectMapper.writeValueAsString(cast);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    static String certification(JsonNode movie) {
        for (String country : List.of("TR", "US")) {
            for (JsonNode entry : movie.path("release_dates").path("results")) {
                if (!country.equals(entry.path("iso_3166_1").asText())) continue;
                for (JsonNode release : entry.path("release_dates")) {
                    String value = text(release, "certification");
                    if (value != null) return value;
                }
            }
        }
        return null;
    }

    private static String text(JsonNode node, String field) {
        String value = node.hasNonNull(field) ? node.get(field).asText().trim() : "";
        return value.isEmpty() ? null : value;
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    private ExtrasDto toDto(Video video, VideoExtra extra) {
        return new ExtrasDto(differs(video.getLocalTitle(), video.getTitle()),
                differs(video.getOriginalTitle(), video.getTitle(), video.getLocalTitle()),
                extra == null || extra.getDirectors() == null ? List.of() : Arrays.asList(extra.getDirectors().split(", ")),
                extra == null ? null : extra.getCertification(), cast(extra));
    }

    /** Zaten gösterilen bir adla aynıysa null: ekranda aynı ad iki kez yazılmasın. */
    private static String differs(String title, String... shown) {
        return title == null || Arrays.stream(shown).anyMatch(title::equalsIgnoreCase) ? null : title;
    }

    private List<CastMember> cast(VideoExtra extra) {
        if (extra == null || extra.getCastJson() == null) return List.of();
        try {
            return objectMapper.readValue(extra.getCastJson(), new TypeReference<List<CastRow>>() {}).stream()
                    .map(c -> new CastMember(c.name(), c.character(), c.photoPath() == null ? null : PHOTO_PREFIX + c.photoPath()))
                    .toList();
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private record CastRow(String name, String character, String photoPath) {}

    public record CastMember(String name, String character, String photoUrl) {}

    /** localTitle ve originalTitle yalnız sitedeki addan farklıysa dolu. */
    public record ExtrasDto(String localTitle, String originalTitle, List<String> directors, String certification,
                            List<CastMember> cast) {}
}
