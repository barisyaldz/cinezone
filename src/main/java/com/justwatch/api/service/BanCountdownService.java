package com.justwatch.api.service;

import com.justwatch.api.model.UserSanction;
import com.justwatch.api.repository.UserSanctionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.awt.image.IndexColorModel;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ban e-postasındaki geri sayım: e-posta istemcileri JavaScript çalıştırmaz, bu yüzden sayaç
 * hareketli GIF'tir. E-posta her açıldığında görsel yeniden istenir; sunucu o anki kalan süreden
 * başlayan 60 karelik (saniyede bir) GIF üretir. Son karede durur (döngü yok: geri sarılmasın).
 *
 * Görsel 2x çözünürlükte çizilir (telefonda net), renkler sabit bir palete eşlenir (GIF 256 renk)
 * ve ilk kareden sonra yalnız değişen bölge yazılır: 60 kare birkaç on KB tutar.
 *
 * Adres imzalıdır (HMAC): sanction id'leri sırayla denenip başkalarının ban bitişi okunamaz.
 */
@Service
public class BanCountdownService {

    static final int FRAMES = 60;
    private static final int SCALE = 2;
    static final int WIDTH = 520;
    static final int HEIGHT = 150;

    private static final Color CANVAS = new Color(0x1a1a2e);   // e-posta kartının rengi: görsel kenarsız görünür
    private static final Color BUTTON = new Color(0x6d28d9);
    private static final Color TILE = new Color(0x3b0f80);
    private static final Color DIGIT = Color.WHITE;
    private static final Color LABEL = new Color(0xc4b5fd);
    private static final String[] UNITS = {"GÜN", "SAAT", "DAKİKA", "SANİYE"};

    private static final IndexColorModel PALETTE = buildPalette();
    private static final String FONT = pickFont();

    private final UserSanctionRepository sanctionRepository;
    private final byte[] signingKey;
    private final Clock clock;
    /** Aynı saniyede gelen istekler (Gmail proxy'si, yenileme) aynı görseli alır. */
    private final Map<Long, CachedGif> cache = new ConcurrentHashMap<>();

    @Autowired
    public BanCountdownService(UserSanctionRepository sanctionRepository,
                               @Value("${app.jwt.secret}") String secret) {
        this(sanctionRepository, secret, Clock.systemDefaultZone());
    }

    BanCountdownService(UserSanctionRepository sanctionRepository, String secret, Clock clock) {
        this.sanctionRepository = sanctionRepository;
        this.signingKey = (secret + ":ban-countdown").getBytes(StandardCharsets.UTF_8);
        this.clock = clock;
    }

    // ------------------------------------------------------------ adres imzası

    public String sign(Long sanctionId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
            byte[] h = mac.doFinal(String.valueOf(sanctionId).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(h, 16));
        } catch (Exception e) {
            throw new IllegalStateException("İmza üretilemedi", e);
        }
    }

    public boolean verify(Long sanctionId, String token) {
        if (sanctionId == null || token == null) return false;
        return MessageDigest.isEqual(sign(sanctionId).getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8));
    }

    // ------------------------------------------------------------ görsel

    /** Yaptırımın şu anki durumuna göre GIF: kalan süre, ya da "sona erdi" / "kaldırıldı". */
    public byte[] gifFor(Long sanctionId) {
        LocalDateTime now = LocalDateTime.now(clock);
        long second = now.toEpochSecond(java.time.ZoneOffset.UTC);
        CachedGif hit = cache.get(sanctionId);
        if (hit != null && hit.second == second) return hit.bytes;

        UserSanction s = sanctionRepository.findById(sanctionId).orElse(null);
        byte[] gif;
        if (s == null || s.getExpiresAt() == null) {
            gif = message("Süresiz yaptırım");
        } else if (s.getRevokedAt() != null) {
            gif = message("Yasağınız kaldırıldı");
        } else {
            long remaining = Math.max(0, Duration.between(now, s.getExpiresAt()).getSeconds());
            gif = remaining == 0 ? message("Ceza süreniz doldu") : countdown(remaining);
        }
        if (cache.size() > 500) cache.clear();
        cache.put(sanctionId, new CachedGif(second, gif));
        return gif;
    }

    /** 60 kare, her biri bir saniye: remaining, remaining-1, ... (0'da durur). */
    byte[] countdown(long remaining) {
        int frames = (int) Math.min(FRAMES, remaining + 1);
        List<BufferedImage> images = new ArrayList<>(frames);
        for (int i = 0; i < frames; i++) images.add(drawCountdown(remaining - i));
        return encode(images);
    }

    byte[] message(String text) {
        BufferedImage img = canvas();
        Graphics2D g = graphics(img);
        drawButton(g);
        // Yazı kutu zemininde: paletteki kutu↔rakam geçişi kenarları temiz tutar.
        g.setColor(TILE);
        g.fill(new RoundRectangle2D.Float(16 * SCALE, 23 * SCALE, (WIDTH - 32) * SCALE, 104 * SCALE, 14 * SCALE, 14 * SCALE));
        g.setColor(DIGIT);
        g.setFont(new Font(FONT, Font.BOLD, 30 * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, (img.getWidth() - fm.stringWidth(text)) / 2, (img.getHeight() + fm.getAscent() - fm.getDescent()) / 2);
        g.dispose();
        return encode(List.of(img));
    }

    private BufferedImage drawCountdown(long seconds) {
        long[] values = {seconds / 86400, (seconds % 86400) / 3600, (seconds % 3600) / 60, seconds % 60};
        BufferedImage img = canvas();
        Graphics2D g = graphics(img);
        drawButton(g);

        int pad = 16 * SCALE, gap = 10 * SCALE;
        int top = 23 * SCALE, tileH = 104 * SCALE;
        int tileW = (img.getWidth() - 2 * pad - 3 * gap) / 4;
        Font digitFont = new Font(FONT, Font.BOLD, 46 * SCALE);
        Font labelFont = new Font(FONT, Font.BOLD, 13 * SCALE);

        for (int i = 0; i < 4; i++) {
            int x = pad + i * (tileW + gap);
            g.setColor(TILE);
            g.fill(new RoundRectangle2D.Float(x, top, tileW, tileH, 14 * SCALE, 14 * SCALE));

            String digits = String.valueOf(values[i]);
            g.setColor(DIGIT);
            // Çok uzun banlarda gün 6-7 hane olabilir: kutuya sığana kadar küçült.
            Font fitted = digitFont;
            while (g.getFontMetrics(fitted).stringWidth(digits) > tileW - 16 * SCALE && fitted.getSize() > 14 * SCALE) {
                fitted = fitted.deriveFont((float) fitted.getSize() - SCALE);
            }
            g.setFont(fitted);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(digits, x + (tileW - fm.stringWidth(digits)) / 2, top + 62 * SCALE);

            g.setColor(LABEL);
            g.setFont(labelFont);
            fm = g.getFontMetrics();
            g.drawString(UNITS[i], x + (tileW - fm.stringWidth(UNITS[i])) / 2, top + 88 * SCALE);
        }
        g.dispose();
        return img;
    }

    private static BufferedImage canvas() {
        return new BufferedImage(WIDTH * SCALE, HEIGHT * SCALE, BufferedImage.TYPE_INT_RGB);
    }

    private static Graphics2D graphics(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setColor(CANVAS);
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        return g;
    }

    private static void drawButton(Graphics2D g) {
        g.setColor(BUTTON);
        g.fill(new RoundRectangle2D.Float(0, 10 * SCALE, WIDTH * SCALE, 130 * SCALE, 24 * SCALE, 24 * SCALE));
    }

    // ------------------------------------------------------------ GIF kodlama

    /**
     * Kareleri sabit palete indirger ve yazar. İlk kare tam, sonrakiler yalnız önceki kareden
     * farklı olan dikdörtgen (çoğu saniye yalnız SANİYE kutusu değişir).
     */
    private static byte[] encode(List<BufferedImage> frames) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
            writer.setOutput(ios);
            int w = frames.get(0).getWidth(), h = frames.get(0).getHeight();
            writer.prepareWriteSequence(streamMetadata(writer, w, h));

            Map<Integer, Byte> lookup = new HashMap<>();
            byte[] previous = null;
            for (BufferedImage frame : frames) {
                byte[] idx = quantize(frame, lookup);
                int[] box = previous == null ? new int[]{0, 0, w, h} : changedBox(previous, idx, w, h);
                BufferedImage part = indexed(idx, w, box);
                writer.writeToSequence(new IIOImage(part, null, frameMetadata(writer, part, box)), null);
                previous = idx;
            }
            writer.endWriteSequence();
            writer.dispose();
            ios.flush();
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Sayaç görseli üretilemedi", e);
        }
    }

    /**
     * Palet GIF'e bir kez, global renk tablosu olarak yazılır. Verilmezse yazıcı kendi varsayılan
     * paletini koyuyor ve indeksler yanlış renklere düşüyor (zemin siyah, rakamlar pembe çıkıyordu).
     */
    private static IIOMetadata streamMetadata(ImageWriter writer, int w, int h) throws IOException {
        IIOMetadata meta = writer.getDefaultStreamMetadata(writer.getDefaultWriteParam());
        String format = meta.getNativeMetadataFormatName();
        IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(format);

        IIOMetadataNode screen = child(root, "LogicalScreenDescriptor");
        screen.setAttribute("logicalScreenWidth", String.valueOf(w));
        screen.setAttribute("logicalScreenHeight", String.valueOf(h));
        screen.setAttribute("colorResolution", "8");
        screen.setAttribute("pixelAspectRatio", "0");

        IIOMetadataNode table = child(root, "GlobalColorTable");
        while (table.getLength() > 0) table.removeChild(table.getFirstChild());
        table.setAttribute("sizeOfGlobalColorTable", "256");
        table.setAttribute("sortFlag", "FALSE");
        table.setAttribute("backgroundColorIndex", "0");
        for (int i = 0; i < 256; i++) {
            IIOMetadataNode e = new IIOMetadataNode("ColorTableEntry");
            e.setAttribute("index", String.valueOf(i));
            e.setAttribute("red", String.valueOf(PALETTE.getRed(i)));
            e.setAttribute("green", String.valueOf(PALETTE.getGreen(i)));
            e.setAttribute("blue", String.valueOf(PALETTE.getBlue(i)));
            table.appendChild(e);
        }
        meta.setFromTree(format, root);
        return meta;
    }

    private static IIOMetadata frameMetadata(ImageWriter writer, BufferedImage part, int[] box) throws IOException {
        ImageWriteParam param = writer.getDefaultWriteParam();
        // createFromRenderedImage, TYPE_BYTE_INDEXED görselde bizim paletimizi değil Java'nın
        // standart paletini alıyor; tür paletle birlikte açıkça kurulur.
        ImageTypeSpecifier type = new ImageTypeSpecifier(PALETTE, part.getSampleModel());
        IIOMetadata meta = writer.getDefaultImageMetadata(type, param);
        String format = meta.getNativeMetadataFormatName();
        IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(format);
        // Her karede 768 baytlık yerel palet gereksiz: global tablo (streamMetadata) kullanılır.
        for (int i = root.getLength() - 1; i >= 0; i--) {
            if ("LocalColorTable".equals(root.item(i).getNodeName())) root.removeChild(root.item(i));
        }

        IIOMetadataNode gce = child(root, "GraphicControlExtension");
        gce.setAttribute("disposalMethod", "doNotDispose");
        gce.setAttribute("userInputFlag", "FALSE");
        gce.setAttribute("transparentColorFlag", "FALSE");
        gce.setAttribute("delayTime", "100");           // 1/100 sn: 1 saniye
        gce.setAttribute("transparentColorIndex", "0");

        IIOMetadataNode desc = child(root, "ImageDescriptor");
        desc.setAttribute("imageLeftPosition", String.valueOf(box[0]));
        desc.setAttribute("imageTopPosition", String.valueOf(box[1]));
        desc.setAttribute("imageWidth", String.valueOf(box[2]));
        desc.setAttribute("imageHeight", String.valueOf(box[3]));
        desc.setAttribute("interlaceFlag", "FALSE");

        meta.setFromTree(format, root);
        return meta;
    }

    private static IIOMetadataNode child(IIOMetadataNode root, String name) {
        for (int i = 0; i < root.getLength(); i++) {
            if (root.item(i).getNodeName().equalsIgnoreCase(name)) return (IIOMetadataNode) root.item(i);
        }
        IIOMetadataNode node = new IIOMetadataNode(name);
        root.appendChild(node);
        return node;
    }

    /** Her pikseli paletteki en yakın renge eşler; aynı renk tekrar hesaplanmaz. */
    private static byte[] quantize(BufferedImage img, Map<Integer, Byte> lookup) {
        int w = img.getWidth(), h = img.getHeight();
        int[] rgb = img.getRGB(0, 0, w, h, null, 0, w);
        byte[] out = new byte[rgb.length];
        for (int i = 0; i < rgb.length; i++) {
            int c = rgb[i] & 0xffffff;
            Byte b = lookup.get(c);
            if (b == null) {
                b = nearest(c);
                lookup.put(c, b);
            }
            out[i] = b;
        }
        return out;
    }

    private static byte nearest(int c) {
        int r = c >> 16 & 0xff, g = c >> 8 & 0xff, b = c & 0xff;
        int best = 0, bestDist = Integer.MAX_VALUE;
        for (int i = 0; i < PALETTE.getMapSize(); i++) {
            int dr = r - PALETTE.getRed(i), dg = g - PALETTE.getGreen(i), db = b - PALETTE.getBlue(i);
            int d = dr * dr + dg * dg + db * db;
            if (d < bestDist) { bestDist = d; best = i; }
        }
        return (byte) best;
    }

    /** {x, y, genişlik, yükseklik}; hiçbir şey değişmediyse 1x1 (GIF'te boş kare olmaz). */
    private static int[] changedBox(byte[] a, byte[] b, int w, int h) {
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                if (a[row + x] != b[row + x]) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        if (maxX < 0) return new int[]{0, 0, 1, 1};
        return new int[]{minX, minY, maxX - minX + 1, maxY - minY + 1};
    }

    private static BufferedImage indexed(byte[] idx, int fullWidth, int[] box) {
        BufferedImage img = new BufferedImage(box[2], box[3], BufferedImage.TYPE_BYTE_INDEXED, PALETTE);
        byte[] dst = ((DataBufferByte) img.getRaster().getDataBuffer()).getData();
        for (int y = 0; y < box[3]; y++) {
            System.arraycopy(idx, (box[1] + y) * fullWidth + box[0], dst, y * box[2], box[2]);
        }
        return img;
    }

    /**
     * 4 renk geçişi x 64 ton = 256 renk: kenar yumuşatmanın ürettiği ara tonların hepsi bu
     * geçişlerin üzerindedir (zemin↔düğme, düğme↔kutu, kutu↔rakam, kutu↔etiket).
     */
    private static IndexColorModel buildPalette() {
        Color[][] ramps = {{CANVAS, BUTTON}, {BUTTON, TILE}, {TILE, DIGIT}, {TILE, LABEL}};
        byte[] r = new byte[256], g = new byte[256], b = new byte[256];
        int i = 0;
        for (Color[] ramp : ramps) {
            for (int step = 0; step < 64; step++, i++) {
                float t = step / 63f;
                r[i] = (byte) Math.round(ramp[0].getRed() + (ramp[1].getRed() - ramp[0].getRed()) * t);
                g[i] = (byte) Math.round(ramp[0].getGreen() + (ramp[1].getGreen() - ramp[0].getGreen()) * t);
                b[i] = (byte) Math.round(ramp[0].getBlue() + (ramp[1].getBlue() - ramp[0].getBlue()) * t);
            }
        }
        return new IndexColorModel(8, 256, r, g, b);
    }

    /** Türkçe harfleri (Ğ, İ, Ş) düzgün çizen ilk kurulu yazı tipi. */
    private static String pickFont() {
        Set<String> installed = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : List.of("Segoe UI", "Arial", "Helvetica", "DejaVu Sans", "Liberation Sans")) {
            if (installed.contains(f)) return f;
        }
        return Font.SANS_SERIF;
    }

    private record CachedGif(long second, byte[] bytes) {}
}
