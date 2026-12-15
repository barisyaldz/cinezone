package com.justwatch.api.service;

import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoRepository;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Film dosyasının yanına konan altyazılar. "Film.mp4" için "Film.tr.srt", "Film.en.vtt" gibi; dil
 * yazılmazsa ("Film.srt") Türkçe sayılır. SRT, tarayıcının anladığı WebVTT'ye anında çevrilir.
 */
@Service
public class SubtitleService {

    private static final long MAX_SIZE = 2 * 1024 * 1024;
    private static final Map<String, String> LABELS = Map.of("tr", "Türkçe", "en", "İngilizce", "de", "Almanca",
            "fr", "Fransızca", "es", "İspanyolca", "it", "İtalyanca", "ar", "Arapça", "ru", "Rusça");

    private final VideoRepository videoRepository;
    private final MediaStorage mediaStorage;

    public SubtitleService(VideoRepository videoRepository, MediaStorage mediaStorage) {
        this.videoRepository = videoRepository;
        this.mediaStorage = mediaStorage;
    }

    public List<SubtitleDto> list(Long videoId) {
        return files(videoId).keySet().stream()
                .map(lang -> new SubtitleDto(lang, LABELS.getOrDefault(lang, lang.toUpperCase(Locale.ROOT)),
                        "/api/media/subtitles/" + videoId + "/" + lang))
                .toList();
    }

    public String webVtt(Long videoId, String lang) {
        Path file = files(videoId).get(lang);
        if (file == null) throw new NotFoundException("Altyazı bulunamadı.");
        try {
            if (Files.size(file) > MAX_SIZE) throw new NotFoundException("Altyazı bulunamadı.");
            return toWebVtt(decode(Files.readAllBytes(file)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Map<String, Path> files(Long videoId) {
        String videoFile = videoRepository.findById(videoId).map(Video::getLocalVideoPath).orElse(null);
        return videoFile == null ? Map.of() : new TreeMap<>(mediaStorage.findSubtitles(videoFile)).descendingMap(); // tr önce
    }

    /** Türkçe altyazıların çoğu eski Windows kodlamasındadır; UTF-8 olarak okunamıyorsa o denenir. */
    static String decode(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1254"));
        }
    }

    static String toWebVtt(String text) {
        String clean = text.replace("﻿", "").replace("\r\n", "\n").replace('\r', '\n');
        if (clean.startsWith("WEBVTT")) return clean;
        return "WEBVTT\n\n" + clean.replaceAll("(\\d{2}:\\d{2}:\\d{2}),(\\d{3})", "$1.$2");
    }

    public record SubtitleDto(String lang, String label, String url) {}
}
