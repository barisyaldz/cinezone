package com.justwatch.api.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * TMDB içe aktarma.
 *
 * Bu servis DIS bir servise bağlıdır; test asla gerçek TMDB'ye çıkmaz.
 * İçerideki RestTemplate MockRestServiceServer ile kesilir, böylece hem
 * "TMDB şu cevabı verirse ne oluyor" hem de "TMDB çökerse ne oluyor"
 * senaryoları ağsız çalışır.
 *
 * Kritik nokta: içe aktarma TEKRARLANABILIR olmalı. Aynı filmi iki kez
 * almak yeni satır açmamalı (önce tmdbId, sonra başlık+tarih ile eşleşme),
 * ve TMDB'nin fragman alanı boş geldiğinde ELDEKI fragman silinmemeli.
 *
 * NOT: RestTemplate constructor içinde "new" ile üretildiği için enjekte
 * edilemiyor; burada reflection ile bağlanıyor. Üretim kodunda RestTemplate
 * (veya RestTemplateBuilder) constructor'dan alınsaydı bu gerekmezdi.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TmdbServiceTest {

    private static final String BASE = "http://tmdb.test/3";
    private static final String KEY = "test-key";

    @Mock private VideoRepository videoRepository;

    private TmdbService tmdbService;
    private MockRestServiceServer tmdbServer;

    @BeforeEach
    void setUp() {
        tmdbService = new TmdbService(videoRepository, new ObjectMapper());
        ReflectionTestUtils.setField(tmdbService, "apiKey", KEY);
        ReflectionTestUtils.setField(tmdbService, "baseUrl", BASE);

        RestTemplate restTemplate = (RestTemplate) ReflectionTestUtils.getField(tmdbService, "restTemplate");
        tmdbServer = MockRestServiceServer.bindTo(restTemplate).ignoreExpectOrder(true).build();

        when(videoRepository.save(any(Video.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private String detailsUrl(long id) {
        return BASE + "/movie/" + id + "?api_key=" + KEY + "&language=en-US";
    }

    private String videosUrl(long id) {
        return BASE + "/movie/" + id + "/videos?api_key=" + KEY + "&language=en-US";
    }

    private void tmdbReturns(long movieId, String detailsJson, String videosJson) {
        tmdbServer.expect(requestTo(detailsUrl(movieId)))
                .andRespond(withSuccess(detailsJson, MediaType.APPLICATION_JSON));
        tmdbServer.expect(requestTo(videosUrl(movieId)))
                .andRespond(withSuccess(videosJson, MediaType.APPLICATION_JSON));
    }

    private static final String NO_VIDEOS = "{\"results\":[]}";

    private Video captureSaved() {
        ArgumentCaptor<Video> saved = ArgumentCaptor.forClass(Video.class);
        verify(videoRepository).save(saved.capture());
        return saved.getValue();
    }

    @Nested
    @DisplayName("importMovie() - alan eşlemesi")
    class FieldMapping {

        @Test
        @DisplayName("TMDB alanları film kaydına doğru esleşir")
        void tmdbFieldsAreMappedOntoTheVideo() {
            tmdbReturns(603, """
                    {"id":603,"title":"The Matrix","overview":"Bir hacker...",
                     "vote_average":8.7,"release_date":"1999-03-30",
                     "poster_path":"/poster.jpg","backdrop_path":"/backdrop.jpg",
                     "genres":[{"name":"Action"},{"name":"Science Fiction"}]}
                    """, """
                    {"results":[{"site":"YouTube","type":"Trailer","official":true,"key":"vKQi3bBA1y8"}]}
                    """);

            tmdbService.importMovie(603L);

            Video v = captureSaved();
            assertThat(v.getTmdbId()).isEqualTo(603L);
            assertThat(v.getTitle()).isEqualTo("The Matrix");
            assertThat(v.getRating()).isEqualTo(8.7d);
            assertThat(v.getReleaseDate()).isEqualTo(LocalDate.of(1999, 3, 30));
            assertThat(v.getPosterPath()).isEqualTo("/poster.jpg");
            assertThat(v.getBackdropPath()).isEqualTo("/backdrop.jpg");
            assertThat(v.getYoutubeTrailerId()).isEqualTo("vKQi3bBA1y8");
        }

        @Test
        @DisplayName("film süresi (runtime) dakika olarak kaydedilir")
        void runtimeIsSaved() {
            tmdbReturns(603, "{\"id\":603,\"title\":\"The Matrix\",\"runtime\":136}", NO_VIDEOS);

            tmdbService.importMovie(603L);

            assertThat(captureSaved().getDurationMinutes()).isEqualTo(136);
        }

        @Test
        @DisplayName("TMDB süreyi bilmiyorsa (0) eldeki süre silinmez")
        void unknownRuntimeKeepsExistingDuration() {
            Video existing = new Video();
            existing.setTmdbId(603L);
            existing.setDurationMinutes(136);
            when(videoRepository.findByTmdbId(603L)).thenReturn(existing);
            tmdbReturns(603, "{\"id\":603,\"title\":\"The Matrix\",\"runtime\":0}", NO_VIDEOS);

            tmdbService.importMovie(603L);

            assertThat(captureSaved().getDurationMinutes()).isEqualTo(136);
        }

        @Test
        @DisplayName("birden fazla tür virgülle birleştirilir")
        void multipleGenresAreJoined() {
            tmdbReturns(603, """
                    {"id":603,"title":"The Matrix","genres":[{"name":"Action"},{"name":"Science Fiction"}]}
                    """, NO_VIDEOS);

            tmdbService.importMovie(603L);

            assertThat(captureSaved().getGenre()).isEqualTo("Action, Science Fiction");
        }

        @Test
        @DisplayName("tür listesi boş gelirse tür null kalır, boş metin yazılmaz")
        void emptyGenresBecomeNull() {
            tmdbReturns(603, "{\"id\":603,\"title\":\"The Matrix\",\"genres\":[]}", NO_VIDEOS);

            tmdbService.importMovie(603L);

            assertThat(captureSaved().getGenre()).isNull();
        }

        @Test
        @DisplayName("bozuk tarih kaydı patlatmaz, tarih null kalır")
        void unparsableDateBecomesNull() {
            tmdbReturns(603, "{\"id\":603,\"title\":\"The Matrix\",\"release_date\":\"yakında\"}", NO_VIDEOS);

            tmdbService.importMovie(603L);

            assertThat(captureSaved().getReleaseDate()).isNull();
        }

        @Test
        @DisplayName("boş tarih alanı null olur")
        void blankDateBecomesNull() {
            tmdbReturns(603, "{\"id\":603,\"title\":\"The Matrix\",\"release_date\":\"\"}", NO_VIDEOS);

            tmdbService.importMovie(603L);

            assertThat(captureSaved().getReleaseDate()).isNull();
        }

        @Test
        @DisplayName("başlığı olmayan kayıt içe aktarılmaz")
        void movieWithoutTitleIsRejected() {
            tmdbReturns(603, "{\"id\":603,\"overview\":\"açıklama\"}", NO_VIDEOS);

            assertThatThrownBy(() -> tmdbService.importMovie(603L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("TMDB içe aktarma başarısız");

            verify(videoRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("fragman seçimi")
    class TrailerSelection {

        @Test
        @DisplayName("resmi YouTube fragmanı önceliklidir")
        void officialTrailerWins() {
            tmdbReturns(603, "{\"id\":603,\"title\":\"The Matrix\"}", """
                    {"results":[
                      {"site":"YouTube","type":"Trailer","official":false,"key":"resmi-degil"},
                      {"site":"YouTube","type":"Trailer","official":true,"key":"resmi"}]}
                    """);

            tmdbService.importMovie(603L);

            assertThat(captureSaved().getYoutubeTrailerId()).isEqualTo("resmi");
        }

        @Test
        @DisplayName("resmi fragman yoksa resmi olmayan YouTube fragmanına düşülür")
        void fallsBackToUnofficialTrailer() {
            tmdbReturns(603, "{\"id\":603,\"title\":\"The Matrix\"}", """
                    {"results":[{"site":"YouTube","type":"Trailer","official":false,"key":"resmi-degil"}]}
                    """);

            tmdbService.importMovie(603L);

            assertThat(captureSaved().getYoutubeTrailerId()).isEqualTo("resmi-degil");
        }

        @Test
        @DisplayName("YouTube dışı kaynak ve fragman olmayan türler seçilmez")
        void nonYoutubeAndNonTrailerAreIgnored() {
            tmdbReturns(603, "{\"id\":603,\"title\":\"The Matrix\"}", """
                    {"results":[
                      {"site":"Vimeo","type":"Trailer","official":true,"key":"vimeo"},
                      {"site":"YouTube","type":"Teaser","official":true,"key":"teaser"}]}
                    """);

            tmdbService.importMovie(603L);

            assertThat(captureSaved().getYoutubeTrailerId()).isNull();
        }

        @Test
        @DisplayName("REGRESYON: TMDB fragman döndürmezse ELDEKI fragman silinmez")
        void existingTrailerIsNotWipedWhenTmdbHasNone() {
            Video existing = Fixtures.video(5L, "The Matrix");
            existing.setYoutubeTrailerId("eldeki-fragman");
            when(videoRepository.findByTmdbId(603L)).thenReturn(existing);
            tmdbReturns(603, "{\"id\":603,\"title\":\"The Matrix\"}", NO_VIDEOS);

            tmdbService.importMovie(603L);

            assertThat(captureSaved().getYoutubeTrailerId()).isEqualTo("eldeki-fragman");
        }
    }

    @Nested
    @DisplayName("mükerrer kayıt önleme")
    class Deduplication {

        @Test
        @DisplayName("REGRESYON: aynı filmi ikinci kez almak YENI satır açmaz (tmdbId ile eşleşir)")
        void reimportUpdatesTheExistingRowByTmdbId() {
            Video existing = Fixtures.video(5L, "Eski Başlık");
            when(videoRepository.findByTmdbId(603L)).thenReturn(existing);
            tmdbReturns(603, "{\"id\":603,\"title\":\"The Matrix\"}", NO_VIDEOS);

            tmdbService.importMovie(603L);

            Video saved = captureSaved();
            assertThat(saved).isSameAs(existing);
            assertThat(saved.getId()).isEqualTo(5L);
            assertThat(saved.getTitle()).isEqualTo("The Matrix");
            verify(videoRepository, never()).findByTitleIgnoreCaseAndReleaseDate(anyString(), any());
        }

        @Test
        @DisplayName("tmdbId eşleşmezse başlık+tarih ile mevcut kayıt aranır (elle eklenmiş filmler)")
        void fallsBackToTitleAndDateMatching() {
            Video existing = Fixtures.video(5L, "The Matrix");
            when(videoRepository.findByTmdbId(603L)).thenReturn(null);
            when(videoRepository.findByTitleIgnoreCaseAndReleaseDate("The Matrix", LocalDate.of(1999, 3, 30)))
                    .thenReturn(existing);
            tmdbReturns(603, "{\"id\":603,\"title\":\"The Matrix\",\"release_date\":\"1999-03-30\"}", NO_VIDEOS);

            tmdbService.importMovie(603L);

            assertThat(captureSaved()).isSameAs(existing);
            assertThat(existing.getTmdbId()).isEqualTo(603L);
        }

        @Test
        @DisplayName("hiçbir eşleşme yoksa yeni kayıt açılır")
        void createsNewRowWhenNothingMatches() {
            when(videoRepository.findByTmdbId(603L)).thenReturn(null);
            when(videoRepository.findByTitleIgnoreCaseAndReleaseDate(anyString(), any())).thenReturn(null);
            tmdbReturns(603, "{\"id\":603,\"title\":\"The Matrix\"}", NO_VIDEOS);

            tmdbService.importMovie(603L);

            assertThat(captureSaved().getId()).isNull();
        }
    }

    @Nested
    @DisplayName("dis servis arızaları")
    class ExternalFailures {

        @Test
        @DisplayName("TMDB 500 dönerse içe aktarma anlaşılır hata ile durur, yarım kayıt yazılmaz")
        void serverErrorFailsCleanly() {
            tmdbServer.expect(requestTo(detailsUrl(603)))
                    .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

            assertThatThrownBy(() -> tmdbService.importMovie(603L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("TMDB içe aktarma başarısız");

            verify(videoRepository, never()).save(any());
        }

        @Test
        @DisplayName("geçersiz anahtar (401) içe aktarmayı durdurur")
        void unauthorizedFailsCleanly() {
            tmdbServer.expect(requestTo(detailsUrl(603)))
                    .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

            assertThatThrownBy(() -> tmdbService.importMovie(603L))
                    .isInstanceOf(RuntimeException.class);

            verify(videoRepository, never()).save(any());
        }

        @Test
        @DisplayName("bozuk JSON gelirse kayıt yazılmaz")
        void malformedJsonFailsCleanly() {
            tmdbReturns(603, "{bu json değil", NO_VIDEOS);

            assertThatThrownBy(() -> tmdbService.importMovie(603L))
                    .isInstanceOf(RuntimeException.class);

            verify(videoRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("toplu içe aktarma")
    class BulkImport {

        @Test
        @DisplayName("limit aşılınca kalan sonuçlar için TMDB'ye HİÇ gidilmez")
        void limitStopsFurtherRequests() {
            tmdbServer.expect(requestTo(BASE + "/movie/popular?api_key=" + KEY + "&page=1&language=en-US"))
                    .andRespond(withSuccess("{\"results\":[{\"id\":1},{\"id\":2},{\"id\":3}]}",
                            MediaType.APPLICATION_JSON));
            tmdbReturns(1, "{\"id\":1,\"title\":\"Birinci\"}", NO_VIDEOS);

            assertThat(tmdbService.importPopularMovies(1, 1)).hasSize(1);

            // 2 ve 3 numaralı filmler için istek atılmadığını doğrular.
            tmdbServer.verify();
        }

        @Test
        @DisplayName("sonuç listesi boş veya eksikse boş liste döner, hata fırlatılmaz")
        void emptyResultsYieldEmptyList() {
            tmdbServer.expect(requestTo(BASE + "/movie/popular?api_key=" + KEY + "&page=1&language=en-US"))
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

            assertThat(tmdbService.importPopularMovies(10, 1)).isEmpty();
            verify(videoRepository, never()).save(any());
        }

        @Test
        @DisplayName("id'si olmayan sonuç atlanır")
        void resultsWithoutIdAreSkipped() {
            tmdbServer.expect(requestTo(BASE + "/movie/popular?api_key=" + KEY + "&page=1&language=en-US"))
                    .andRespond(withSuccess("{\"results\":[{\"title\":\"id yok\"}]}",
                            MediaType.APPLICATION_JSON));

            assertThat(tmdbService.importPopularMovies(10, 1)).isEmpty();
            verify(videoRepository, never()).save(any());
        }
    }

    @Test
    @DisplayName("arama metni boşluklardan arındırılarak TMDB'ye gönderilir")
    void searchQueryIsTrimmed() {
        tmdbServer.expect(requestTo(BASE + "/search/movie?api_key=" + KEY + "&query=matrix&page=1&language=en-US"))
                .andRespond(withSuccess("{\"results\":[]}", MediaType.APPLICATION_JSON));

        tmdbService.searchMovie("  matrix  ", 1);

        tmdbServer.verify();
    }

    @Test
    @DisplayName("null arama metni boş sorguya çevrilir, istek patlamaz")
    void nullQueryBecomesEmpty() {
        tmdbServer.expect(requestTo(BASE + "/search/movie?api_key=" + KEY + "&query=&page=1&language=en-US"))
                .andRespond(withSuccess("{\"results\":[]}", MediaType.APPLICATION_JSON));

        tmdbService.searchMovie(null, 1);

        tmdbServer.verify();
    }
}
