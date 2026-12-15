package com.justwatch.api.service;

import com.justwatch.api.model.SanctionType;
import com.justwatch.api.model.UserSanction;
import com.justwatch.api.repository.UserSanctionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * E-postadaki ban geri sayımı. Görselin kendisi gözle kontrol edilsin diye
 * target/ban-countdown-preview.gif olarak da yazılır.
 */
class BanCountdownServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 20, 12, 0);

    private final UserSanctionRepository repo = mock(UserSanctionRepository.class);
    private final BanCountdownService service = new BanCountdownService(repo, "test-secret",
            Clock.fixed(NOW.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));

    private static int frameCount(byte[] gif) throws Exception {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(gif))) {
            ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
            reader.setInput(in);
            return reader.getNumImages(true);
        }
    }

    @Test
    @DisplayName("süreli ban: 60 karelik (saniyede bir) GIF, boyutu e-posta için makul")
    void countdownHasSixtyFrames() throws Exception {
        UserSanction s = new UserSanction(7L, SanctionType.BAN, "hakaret", 2L, NOW.minusDays(1),
                NOW.plusDays(7).plusHours(4).plusMinutes(13).plusSeconds(42));
        when(repo.findById(5L)).thenReturn(Optional.of(s));

        byte[] gif = service.gifFor(5L);

        assertThat(frameCount(gif)).isEqualTo(BanCountdownService.FRAMES);
        assertThat(gif.length).isLessThan(300_000);
        Files.write(Path.of("target", "ban-countdown-preview.gif"), gif);
    }

    @Test
    @DisplayName("çok uzun banda (165.655 gün) 6 haneli gün kutuya sığdırılır")
    void hugeDayCountFits() throws Exception {
        byte[] gif = service.countdown(165_655L * 86400 + 3 * 3600 + 7 * 60 + 9);
        assertThat(frameCount(gif)).isEqualTo(BanCountdownService.FRAMES);
        Files.write(Path.of("target", "ban-countdown-long-preview.gif"), gif);
    }

    @Test
    @DisplayName("bitmesine 60 saniyeden az kaldıysa 0'da durur")
    void stopsAtZero() throws Exception {
        assertThat(frameCount(service.countdown(5))).isEqualTo(6);
    }

    @Test
    @DisplayName("kaldırılmış ya da süresi dolmuş banda tek karelik bilgi görseli")
    void finishedSanctionShowsMessage() throws Exception {
        UserSanction revoked = new UserSanction(7L, SanctionType.BAN, null, 2L, NOW.minusDays(1), NOW.plusDays(1));
        revoked.revoke(2L, NOW.minusHours(1));
        when(repo.findById(6L)).thenReturn(Optional.of(revoked));
        UserSanction expired = new UserSanction(7L, SanctionType.BAN, null, 2L, NOW.minusDays(2), NOW.minusDays(1));
        when(repo.findById(8L)).thenReturn(Optional.of(expired));

        assertThat(frameCount(service.gifFor(6L))).isEqualTo(1);
        assertThat(frameCount(service.gifFor(8L))).isEqualTo(1);
    }

    @Test
    @DisplayName("imza: doğru imza geçer, başka id'nin imzası ya da değiştirilmiş imza geçmez")
    void signatureProtectsOtherSanctions() {
        String token = service.sign(5L);

        assertThat(service.verify(5L, token)).isTrue();
        assertThat(service.verify(6L, token)).isFalse();
        assertThat(service.verify(5L, token + "x")).isFalse();
        assertThat(service.verify(5L, null)).isFalse();
    }
}
