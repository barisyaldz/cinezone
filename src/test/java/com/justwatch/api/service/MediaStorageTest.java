package com.justwatch.api.service;

import com.justwatch.api.repository.VideoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class MediaStorageTest {

    @TempDir Path root;

    @Test
    @DisplayName("film klasörünün dışına '../' ile çıkılamaz, geçersiz ad hata fırlatmaz")
    void cannotEscapeMediaDir() throws IOException {
        Path media = Files.createDirectory(root.resolve("media"));
        Files.writeString(root.resolve("disarida.mp4"), "x");
        Files.writeString(media.resolve("iceride.MP4"), "x");
        MediaStorage storage = new MediaStorage(mock(VideoRepository.class), media.toString());

        assertThat(storage.find("iceride.MP4")).isPresent();
        assertThat(storage.find("../disarida.mp4")).isEmpty();
        assertThat(storage.find("bozuk\0ad.mp4")).isEmpty();
        assertThat(storage.find(null)).isEmpty();
        assertThat(storage.find("uzantisiz")).isEmpty();
    }
}
