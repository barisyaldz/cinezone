package com.justwatch.api.util;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.OptionalLong;

/**
 * MP4 dosyasının süresini, dosyanın tamamını okumadan "moov/mvhd" kutusundan okur.
 * Kutular arasında atlayarak ilerler; 1-2 GB'lık bir filmde bile birkaç yüz bayt okunur.
 * moov kutusu dosyanın başında da sonunda da olabilir, ikisi de desteklenir.
 */
public final class Mp4Duration {

    private Mp4Duration() {}

    /** Süre (saniye, aşağı yuvarlanmış); dosya okunamaz ya da MP4 değilse boş. */
    public static OptionalLong seconds(Path file) {
        try (RandomAccessFile f = new RandomAccessFile(file.toFile(), "r")) {
            long moov = findBox(f, 0, f.length(), "moov");
            if (moov < 0) return OptionalLong.empty();
            long moovEnd = moov + boxSize(f, moov);
            long mvhd = findBox(f, moov + headerSize(f, moov), moovEnd, "mvhd");
            if (mvhd < 0) return OptionalLong.empty();

            f.seek(mvhd + headerSize(f, mvhd));
            int version = f.readUnsignedByte();
            f.skipBytes(3); // flags
            long timescale;
            long duration;
            if (version == 1) {
                f.skipBytes(16); // creation + modification (64 bit)
                timescale = f.readInt() & 0xFFFFFFFFL;
                duration = f.readLong();
            } else {
                f.skipBytes(8);  // creation + modification (32 bit)
                timescale = f.readInt() & 0xFFFFFFFFL;
                duration = f.readInt() & 0xFFFFFFFFL;
            }
            if (timescale == 0 || duration <= 0) return OptionalLong.empty();
            return OptionalLong.of(duration / timescale);
        } catch (IOException | RuntimeException e) {
            return OptionalLong.empty();
        }
    }

    /** [from, to) aralığında verilen türdeki ilk kutunun başlangıç konumu; yoksa -1. */
    private static long findBox(RandomAccessFile f, long from, long to, String type) throws IOException {
        long pos = from;
        while (pos + 8 <= to) {
            long size = boxSize(f, pos);
            f.seek(pos + 4);
            byte[] t = new byte[4];
            f.readFully(t);
            if (type.equals(new String(t, StandardCharsets.ISO_8859_1))) return pos;
            if (size < 8) return -1; // bozuk dosya: sonsuz döngüye girme
            pos += size;
        }
        return -1;
    }

    /** Kutunun toplam boyutu; 1 = 64 bit uzun boyut, 0 = dosya sonuna kadar. */
    private static long boxSize(RandomAccessFile f, long pos) throws IOException {
        f.seek(pos);
        long size = f.readInt() & 0xFFFFFFFFL;
        if (size == 1) {
            f.seek(pos + 8);
            return f.readLong();
        }
        if (size == 0) return f.length() - pos;
        return size;
    }

    private static long headerSize(RandomAccessFile f, long pos) throws IOException {
        f.seek(pos);
        return (f.readInt() & 0xFFFFFFFFL) == 1 ? 16 : 8;
    }
}
