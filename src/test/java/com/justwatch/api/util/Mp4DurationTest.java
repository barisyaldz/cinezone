package com.justwatch.api.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class Mp4DurationTest {

    @TempDir Path dir;

    private static byte[] box(String type, byte[] body) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(8 + body.length);
        out.write(type.getBytes(StandardCharsets.ISO_8859_1));
        out.write(body);
        return bytes.toByteArray();
    }

    private static byte[] mvhdV0(int timescale, int duration) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(0);          // version 0 + flags
        out.writeInt(0);          // creation
        out.writeInt(0);          // modification
        out.writeInt(timescale);
        out.writeInt(duration);
        out.write(new byte[80]);  // geri kalan alanlar
        return box("mvhd", bytes.toByteArray());
    }

    private static byte[] mvhdV1(int timescale, long duration) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(1 << 24);    // version 1 + flags
        out.writeLong(0);
        out.writeLong(0);
        out.writeInt(timescale);
        out.writeLong(duration);
        out.write(new byte[80]);
        return box("mvhd", bytes.toByteArray());
    }

    private Path write(byte[]... boxes) throws IOException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        for (byte[] b : boxes) all.write(b);
        Path p = dir.resolve("film.mp4");
        Files.write(p, all.toByteArray());
        return p;
    }

    @Test
    @DisplayName("moov dosyanın sonunda olsa da (önce büyük mdat) süre okunur")
    void readsDurationWhenMoovIsAtEnd() throws IOException {
        Path p = write(box("ftyp", new byte[8]), box("mdat", new byte[5000]),
                box("moov", mvhdV0(1000, 8_178_500)));

        assertThat(Mp4Duration.seconds(p)).hasValue(8178);
    }

    @Test
    @DisplayName("mvhd sürüm 1 (64 bit süre) desteklenir")
    void readsVersion1() throws IOException {
        Path p = write(box("ftyp", new byte[8]), box("moov", mvhdV1(600, 600L * 6000)));

        assertThat(Mp4Duration.seconds(p)).hasValue(6000);
    }

    @Test
    @DisplayName("MP4 olmayan dosyada boş döner, hata fırlatmaz")
    void nonMp4IsEmpty() throws IOException {
        Path p = dir.resolve("x.txt");
        Files.writeString(p, "bu bir video değil");

        assertThat(Mp4Duration.seconds(p)).isEmpty();
    }
}
