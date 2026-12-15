package com.justwatch.api.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class ImageTypeTest {

    private static byte[] latin1(String s) {
        return s.getBytes(StandardCharsets.ISO_8859_1);
    }

    @Test
    @DisplayName("tür dosyanın ilk baytlarından tanınır")
    void detectsBySignature() {
        assertThat(ImageType.detect(latin1("\u0089PNG\r\n\u001a\n...."))).contains(ImageType.PNG);
        assertThat(ImageType.detect(latin1("ÿØÿà........"))).contains(ImageType.JPEG);
        assertThat(ImageType.detect(latin1("GIF89a......"))).contains(ImageType.GIF);
        assertThat(ImageType.detect(latin1("RIFF1234WEBP"))).contains(ImageType.WEBP);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "GI", "<html><script>", "<svg xmlns=...>", "RIFF1234WAVE"})
    @DisplayName("görsel olmayan ya da yarım içerik tanınmaz")
    void rejectsOtherContent(String content) {
        assertThat(ImageType.detect(latin1(content))).isEmpty();
    }

    @Test
    @DisplayName("sunarken yalnız görsel uzantıları kabul edilir")
    void onlyImageFilenames() {
        assertThat(ImageType.ofFilename("7_1.JPEG")).contains(ImageType.JPEG);
        assertThat(ImageType.ofFilename("7_1.webp")).contains(ImageType.WEBP);
        assertThat(ImageType.ofFilename("7_1.html")).isEmpty();
        assertThat(ImageType.ofFilename("7_1.png.svg")).isEmpty();
        assertThat(ImageType.ofFilename("uzantisiz")).isEmpty();
    }
}
