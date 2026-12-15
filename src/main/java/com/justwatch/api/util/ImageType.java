package com.justwatch.api.util;

import java.util.Locale;
import java.util.Optional;

/**
 * Yüklenebilen görsel türleri. Tür, istemcinin bildirdiği Content-Type'a ya da dosya adına
 * göre değil dosyanın ilk baytlarına göre belirlenir: ikisi de istemci tarafından uydurulabilir.
 */
public enum ImageType {
    PNG("png", "image/png"),
    JPEG("jpg", "image/jpeg"),
    GIF("gif", "image/gif"),
    WEBP("webp", "image/webp");

    /** detect() için okunması gereken bayt sayısı. */
    public static final int HEADER_BYTES = 12;

    private final String extension;
    private final String contentType;

    ImageType(String extension, String contentType) {
        this.extension = extension;
        this.contentType = contentType;
    }

    public String extension() { return extension; }
    public String contentType() { return contentType; }

    public static Optional<ImageType> detect(byte[] header) {
        if (startsWith(header, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) return Optional.of(PNG);
        if (startsWith(header, 0, 0xFF, 0xD8, 0xFF)) return Optional.of(JPEG);
        if (startsWith(header, 0, 'G', 'I', 'F', '8')) return Optional.of(GIF);
        if (startsWith(header, 0, 'R', 'I', 'F', 'F') && startsWith(header, 8, 'W', 'E', 'B', 'P')) return Optional.of(WEBP);
        return Optional.empty();
    }

    public static Optional<ImageType> ofFilename(String filename) {
        String ext = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (ext.equals("jpeg")) return Optional.of(JPEG);
        for (ImageType t : values()) {
            if (t.extension.equals(ext)) return Optional.of(t);
        }
        return Optional.empty();
    }

    private static boolean startsWith(byte[] data, int offset, int... expected) {
        if (data.length < offset + expected.length) return false;
        for (int i = 0; i < expected.length; i++) {
            if ((data[offset + i] & 0xFF) != expected[i]) return false;
        }
        return true;
    }
}
