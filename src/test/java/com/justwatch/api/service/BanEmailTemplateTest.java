package com.justwatch.api.service;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Ban e-postasının içeriği. Gmail'de görülen sorunlara karşı: bitiş tarihi bir kez ve büyük
 * yazılır, başlıklar Türkçe büyük harfle (CSS text-transform değil) yazılır, sayaç kapalıyken
 * kırık görsel bırakılmaz. Önizleme: target/ban-email-preview.html
 */
class BanEmailTemplateTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailService emailService = new EmailService(mailSender);

    @BeforeEach
    void setUp() {
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));
        ReflectionTestUtils.setField(emailService, "fromEmail", "noreply@test.local");
        ReflectionTestUtils.setField(emailService, "frontendUrl", "http://localhost:3000");
        ReflectionTestUtils.setField(emailService, "baseUrl", "http://localhost:8084");
    }

    private String sentHtml() throws Exception {
        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage m = captor.getValue();
        m.saveChanges();
        return htmlOf(m.getContent());
    }

    private static String htmlOf(Object content) throws Exception {
        if (content instanceof String s) return s;
        MimeMultipart mp = (MimeMultipart) content;
        for (int i = 0; i < mp.getCount(); i++) {
            String found = htmlOf(mp.getBodyPart(i).getContent());
            if (found != null && found.contains("<html")) return found;
        }
        return null;
    }

    @Test
    @DisplayName("süreli ban: bitiş tarihi tek yerde ve büyük; başlıklar doğru Türkçe; sayaç kapalıyken görsel yok")
    void timedBanShowsEndOnceAndBig() throws Exception {
        emailService.sendBanEmail("u@test.local", "Ali", false, "Hakaret içerikli mesaj", "Lütfen kurallara uy.",
                LocalDateTime.of(2078, 7, 6, 7, 35), 5L, "imza");

        String html = sentHtml();
        Files.writeString(Path.of("target", "ban-email-preview.html"), html, StandardCharsets.UTF_8);

        assertThat(html).contains("CEZANIZIN BİTİŞ TARİHİ", "SAAT 07:35", "YÖNETİCİNİN MESAJI");
        assertThat(html.split("06\\.07\\.2078", -1)).hasSize(2);   // tarih tam bir kez
        assertThat(html).doesNotContain("text-transform", "<img", "Süre");
    }

    @Test
    @DisplayName("süresiz ban: SÜRESİZ büyük yazılır")
    void permanentBanSaysSuresiz() throws Exception {
        emailService.sendBanEmail("u@test.local", "Ali", true, null, null, null, 5L, "imza");

        assertThat(sentHtml()).contains("CEZA SÜRESİ", "SÜRESİZ", "IP adresleri de yasaklandı");
    }

    @Test
    @DisplayName("sayaç ayarı açıksa görsel eklenir")
    void countdownWhenEnabled() throws Exception {
        ReflectionTestUtils.setField(emailService, "banCountdownEnabled", true);

        emailService.sendBanEmail("u@test.local", "Ali", false, null, null, LocalDateTime.of(2078, 7, 6, 7, 35), 5L, "imza");

        assertThat(sentHtml()).contains("/api/public/ban-countdown/5.gif?t=imza", "CEZA SÜRENİZİN BİTMESİNE");
    }
}
