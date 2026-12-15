package com.justwatch.api.service;

import com.justwatch.api.repository.VideoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Yerel film dosyalarına tek erişim noktası.
 *
 * Film klasörü proje köküyle aynı yer olduğu için içinde .env (veritabanı, e-posta, JWT
 * sırları) ve kaynak kod da var. Bu yüzden klasördeki her dosya değil, yalnızca şu üç
 * koşulu birden sağlayan dosya dışarı verilir:
 *   1. uzantısı bilinen bir video türü (bir admin .env'i film diye kaydetse bile sunulmaz),
 *   2. film klasörünün içinde kalıyor ("../" ile dışarı çıkılamaz),
 *   3. dışarıya sunarken: bir filme kayıtlı (findStreamable).
 */
@Component
public class MediaStorage {

    private static final Map<String, String> VIDEO_TYPES = Map.of(
            "mp4", "video/mp4",
            "m4v", "video/mp4",
            "webm", "video/webm",
            "mkv", "video/x-matroska",
            "mov", "video/quicktime");

    private final VideoRepository videoRepository;
    private final Path dir;

    public MediaStorage(VideoRepository videoRepository, @Value("${app.media-dir:C:/api/}") String mediaDir) {
        this.videoRepository = videoRepository;
        this.dir = Paths.get(mediaDir).toAbsolutePath().normalize();
    }

    /** Herkese açık akış için: dosya bir filme kayıtlı değilse "yok" sayılır. */
    public Optional<Path> findStreamable(String filename) {
        if (contentType(filename) == null || !videoRepository.existsByLocalVideoPath(filename)) {
            return Optional.empty();
        }
        return find(filename);
    }

    /** Sunucunun kendi kullanımı için (süre okuma gibi); kayıt kontrolü yapmaz. */
    public Optional<Path> find(String filename) {
        if (contentType(filename) == null) return Optional.empty();
        try {
            Path file = dir.resolve(filename).normalize();
            return file.startsWith(dir) && Files.isRegularFile(file) && Files.isReadable(file)
                    ? Optional.of(file) : Optional.empty();
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }

    /**
     * Film dosyasının yanındaki altyazılar, dil koduna göre ("Film.tr.srt" -> tr). Yalnız adı film
     * dosyasıyla aynı başlayan .srt ve .vtt dosyaları döner; klasördeki başka dosyaya erişim vermez.
     */
    public Map<String, Path> findSubtitles(String videoFilename) {
        Path video = find(videoFilename).orElse(null);
        if (video == null) return Map.of();
        String name = video.getFileName().toString();
        Pattern pattern = Pattern.compile(Pattern.quote(name.substring(0, name.lastIndexOf('.')))
                + "(?:\\.([a-zA-Z]{2}))?\\.(?:srt|vtt)", Pattern.CASE_INSENSITIVE);
        Map<String, Path> out = new HashMap<>();
        try (Stream<Path> files = Files.list(video.getParent())) {
            files.filter(Files::isRegularFile).sorted().forEach(f -> {
                Matcher m = pattern.matcher(f.getFileName().toString());
                if (m.matches()) out.putIfAbsent(m.group(1) == null ? "tr" : m.group(1).toLowerCase(Locale.ROOT), f);
            });
        } catch (IOException e) {
            return Map.of();
        }
        return out;
    }

    /** Video türü değilse null. */
    public static String contentType(String filename) {
        if (filename == null) return null;
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? null : VIDEO_TYPES.get(filename.substring(dot + 1).toLowerCase(Locale.ROOT));
    }
}
