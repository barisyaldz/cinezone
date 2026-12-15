package com.justwatch.api.web;

import com.justwatch.api.config.SecurityConfig;
import com.justwatch.api.controller.MediaStreamController;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.UserSanctionRepository;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.security.JWTAuthenticationFilter;
import com.justwatch.api.security.JWTUtil;
import com.justwatch.api.service.MediaStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Film akışı. REGRESYON: uç herkese açık ve film klasörü proje kökü olduğu için
 * GET /api/media/stream/.env giriş yapmadan tüm sırları indiriyordu.
 */
@WebMvcTest(controllers = MediaStreamController.class)
@Import({SecurityConfig.class, JWTAuthenticationFilter.class, MediaStorage.class,
        com.justwatch.api.service.SubtitleService.class, com.justwatch.api.exception.GlobalExceptionHandler.class})
class MediaStreamControllerTest {

    @TempDir static Path dir;

    @DynamicPropertySource
    static void mediaDir(DynamicPropertyRegistry registry) {
        registry.add("app.media-dir", () -> dir.toString());
    }

    @Autowired private MockMvc mockMvc;
    @MockitoBean private VideoRepository videoRepository;
    @MockitoBean private JWTUtil jwtUtil;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private UserSanctionRepository userSanctionRepository;

    @BeforeEach
    void files() throws IOException {
        Files.writeString(dir.resolve(".env"), "JWT_SECRET=gizli");
        Files.writeString(dir.resolve("pom.xml"), "<project/>");
        Files.writeString(dir.resolve("film.mp4"), "0123456789");
        Files.writeString(dir.resolve("ozel.mp4"), "kayitsiz");
    }

    @ParameterizedTest
    @ValueSource(strings = {".env", "pom.xml"})
    @DisplayName("video olmayan dosya, yanlışlıkla filme kaydedilmiş olsa bile verilmez")
    void nonVideoFilesAreNeverServed(String name) throws Exception {
        when(videoRepository.existsByLocalVideoPath(anyString())).thenReturn(true);

        mockMvc.perform(get("/api/media/stream/{f}", name)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("klasörde duran ama hiçbir filme kayıtlı olmayan video verilmez")
    void unregisteredVideoIsNotServed() throws Exception {
        mockMvc.perform(get("/api/media/stream/ozel.mp4")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("filme kayıtlı video token'siz oynar")
    void registeredVideoIsServed() throws Exception {
        when(videoRepository.existsByLocalVideoPath("film.mp4")).thenReturn(true);

        mockMvc.perform(get("/api/media/stream/film.mp4"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("video/mp4"))
                .andExpect(content().string("0123456789"));
    }

    @Test
    @DisplayName("sarma (Range) isteği yalnız istenen parçayı döner")
    void rangeRequestReturnsPart() throws Exception {
        when(videoRepository.existsByLocalVideoPath("film.mp4")).thenReturn(true);

        mockMvc.perform(get("/api/media/stream/film.mp4").header("Range", "bytes=2-4"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes 2-4/10"))
                .andExpect(content().string("234"));
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"bytes=-3, bytes 7-9/10, 789", "bytes=5-, bytes 5-9/10, 56789", "bytes=8-500, bytes 8-9/10, 89"})
    @DisplayName("son N bayt, açık uçlu ve dosya sonunu aşan aralıklar çalışır")
    void otherRangeForms(String range, String contentRange, String body) throws Exception {
        when(videoRepository.existsByLocalVideoPath("film.mp4")).thenReturn(true);

        mockMvc.perform(get("/api/media/stream/film.mp4").header("Range", range))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", contentRange))
                .andExpect(content().string(body));
    }

    @ParameterizedTest
    @ValueSource(strings = {"bytes=10-", "bytes=5-2", "bytes=-", "bytes=abc"})
    @DisplayName("geçersiz aralık 416 döner, sunucu hatası vermez")
    void invalidRanges(String range) throws Exception {
        when(videoRepository.existsByLocalVideoPath("film.mp4")).thenReturn(true);

        mockMvc.perform(get("/api/media/stream/film.mp4").header("Range", range))
                .andExpect(status().isRequestedRangeNotSatisfiable());
    }

    @Test
    @DisplayName("ALTYAZI: filmin yanındaki SRT, WebVTT olarak verilir; eski Türkçe kodlama çözülür")
    void subtitleIsConverted() throws Exception {
        givenFilm("film.mp4");
        Files.write(dir.resolve("film.srt"), "1\r\n00:00:01,500 --> 00:00:02,000\r\nŞimdi ağla\r\n"
                .getBytes(java.nio.charset.Charset.forName("windows-1254")));

        mockMvc.perform(get("/api/media/subtitles/1"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/api/media/subtitles/1/tr")));
        String vtt = mockMvc.perform(get("/api/media/subtitles/1/tr"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        org.assertj.core.api.Assertions.assertThat(vtt).startsWith("WEBVTT").contains("00:00:01.500").contains("Şimdi ağla");
    }

    @Test
    @DisplayName("ALTYAZI: yalnız filmin kendi altyazısı verilir, başka dosya ya da dil istenemez")
    void onlyOwnSubtitles() throws Exception {
        givenFilm("ozel.mp4");
        Files.writeString(dir.resolve("baska.en.srt"), "gizli");

        mockMvc.perform(get("/api/media/subtitles/1/en")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/media/subtitles/1/{l}", ".env")).andExpect(status().isNotFound());
    }

    private void givenFilm(String file) {
        com.justwatch.api.model.Video video = com.justwatch.api.support.Fixtures.video(1L, "Film");
        video.setLocalVideoPath(file);
        when(videoRepository.findById(1L)).thenReturn(java.util.Optional.of(video));
    }
}
