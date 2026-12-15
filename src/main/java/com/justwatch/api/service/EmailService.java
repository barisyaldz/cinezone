package com.justwatch.api.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;
import com.justwatch.api.config.AsyncConfig;

import java.io.UnsupportedEncodingException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;

    @Value("${app.base-url}")
    private String baseUrl;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${spring.mail.username}")
    private String fromEmail;

    /**
     * Ban e-postasında canlı geri sayım görseli. Varsayılan kapalı: Gmail görseli kendi sunucusundan
     * çeker ve localhost'taki backend'e ulaşamaz (kırık görsel çıkıyordu). Site internete açılınca
     * (app.base-url herkese açık bir adres olunca) true yapılabilir.
     */
    @Value("${app.mail.ban-countdown:false}")
    private boolean banCountdownEnabled;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendVerificationEmail(String toEmail, String displayName, String code, long ttlMinutes) {
        sendHtmlEmail(toEmail, "Doğrulama Kodunuz - Film Platformu",
                buildVerificationHtml(HtmlUtils.htmlEscape(displayName), code, ttlMinutes));
    }

    public void sendPasswordResetEmail(String toEmail, String displayName, String token) {
        String resetUrl = frontendUrl + "/reset-password?token=" + token;
        sendHtmlEmail(toEmail, "Şifre Sıfırlama", buildPasswordResetHtml(HtmlUtils.htmlEscape(displayName), resetUrl));
    }

    public void sendPasswordResetCode(String toEmail, String displayName, String code, long ttlMinutes) {
        sendHtmlEmail(toEmail, "Şifre Sıfırlama Kodunuz - Film Platformu",
                buildPasswordResetCodeHtml(HtmlUtils.htmlEscape(displayName), code, ttlMinutes));
    }

    /**
     * Doğrulama kotası aşıldığında kullanıcıyı bilgilendirir.
     *
     * @param passwordReset true ise şifre sıfırlama, false ise e-posta doğrulama akışı
     * @param sendLimit     true ise kod isteme limiti, false ise deneme limiti aşıldı
     */
    public void sendVerificationLockedEmail(String toEmail, String displayName,
                                            boolean passwordReset, boolean sendLimit,
                                            LocalDateTime lockedUntil) {
        String islem = passwordReset ? "Şifre sıfırlama" : "E-posta doğrulama";
        String sebep = sendLimit
                ? "24 saat içinde izin verilen en fazla " + VerificationThrottleService.MAX_SENDS
                  + " kod gönderme hakkınızı kullandınız."
                : "24 saat içinde izin verilen en fazla " + VerificationThrottleService.MAX_ATTEMPTS
                  + " kod deneme hakkınızı kullandınız.";

        sendHtmlEmail(toEmail,
                "Güvenlik Uyarısı: " + islem + " geçici olarak kilitlendi",
                buildLockedHtml(HtmlUtils.htmlEscape(displayName), islem, sebep, formatTr(lockedUntil)));
    }

    /** Yönetici girişinin ikinci adımı. Senkron: gönderilemezse kullanıcı bunu hemen görmelidir. */
    public void sendLoginCode(String toEmail, String displayName, String code, long ttlMinutes) {
        sendHtmlEmail(toEmail, "Giriş Kodunuz - Film Platformu", """
                <!DOCTYPE html>
                <html>
                <head><meta charset="UTF-8"></head>
                <body style="font-family:Arial,sans-serif;background:#0e0e1a;color:#fff;padding:40px;margin:0">
                  <div style="max-width:600px;margin:0 auto;background:#1a1a2e;border-radius:12px;padding:40px">
                    <h1 style="color:#a78bfa;margin-bottom:4px;font-size:26px;font-weight:900">Film Platformu</h1>
                    <p style="color:#8892aa;font-size:13px;margin-bottom:32px">Hesap güvenliği</p>
                    <h2 style="color:#fff;margin-bottom:20px;font-size:20px">Yönetici Girişi</h2>
                    <p style="color:#ccc;font-size:16px">Merhaba <strong style="color:#fff">%s</strong>,</p>
                    <p style="color:#ccc;font-size:15px;margin-bottom:28px;line-height:1.6">
                      Girişinizi tamamlamak için aşağıdaki <strong style="color:#fff">6 haneli kodu</strong> girin:
                    </p>
                    <div style="text-align:center;margin:8px 0 32px">
                      <div style="display:inline-block;background:#22223b;border:2px solid #7928ca;
                                  border-radius:12px;padding:20px 40px">
                        <span style="font-size:42px;font-weight:900;letter-spacing:10px;color:#fff;font-family:monospace">%s</span>
                      </div>
                    </div>
                    <p style="color:#8892aa;font-size:14px;margin-bottom:8px">Bu kod <strong style="color:#ccc">%s dakika</strong> geçerlidir. Kimseyle paylaşmayın.</p>
                    <p style="color:#fca5a5;font-size:14px;line-height:1.6">Bu girişi siz yapmadıysanız şifreniz başkasının
                      elinde olabilir: şifrenizi hemen değiştirin.</p>
                  </div>
                </body>
                </html>
                """.formatted(HtmlUtils.htmlEscape(displayName), code, ttlMinutes));
    }

    /** Başarılı girişten sonra kullanıcıya gönderilen bilgilendirme. */
    public void sendLoginAlertEmail(String toEmail, String displayName, LocalDateTime when,
                                    String ip, String location, String device, boolean newDevice) {
        String subject = newDevice
                ? "Yeni bir cihazdan giriş yapıldı"
                : "Hesabınıza giriş yapıldı";

        sendHtmlEmail(toEmail, subject,
                buildLoginAlertHtml(HtmlUtils.htmlEscape(displayName), formatTr(when), ip, location, device, newDevice));
    }

    /**
     * Destek ekibinin yanıtı. Hesabına giremeyen (banlı) kullanıcı bildirimi sitede göremediği
     * için yanıt metni e-postayla gider. Async: ekip üyesi SMTP'yi beklemez; hata yalnız loglanır.
     */
    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    public void sendSupportReplyEmail(String toEmail, String displayName, Long ticketId, String subject, String reply) {
        try {
            sendHtmlEmail(toEmail, "Destek talebiniz yanıtlandı (#" + ticketId + ")",
                    buildSupportReplyHtml(HtmlUtils.htmlEscape(displayName), ticketId,
                            HtmlUtils.htmlEscape(subject), HtmlUtils.htmlEscape(reply).replace("\n", "<br>")));
        } catch (RuntimeException e) {
            log.warn("Destek yanıtı e-postası gönderilemedi. ticketId={}", ticketId, e);
        }
    }

    private String buildSupportReplyHtml(String displayName, Long ticketId, String subject, String reply) {
        return """
                <!DOCTYPE html>
                <html>
                <head><meta charset="UTF-8"></head>
                <body style="font-family:Arial,sans-serif;background:#0e0e1a;color:#fff;padding:40px;margin:0">
                  <div style="max-width:600px;margin:0 auto;background:#1a1a2e;border-radius:12px;padding:40px">
                    <h1 style="color:#a78bfa;margin-bottom:4px;font-size:26px;font-weight:900">Film Platformu</h1>
                    <p style="color:#8892aa;font-size:13px;margin-bottom:32px">Destek ekibi</p>
                    <h2 style="color:#fff;margin-bottom:20px;font-size:20px">Talebiniz yanıtlandı (#%d)</h2>
                    <p style="color:#ccc;font-size:16px;margin-bottom:8px">Merhaba <strong style="color:#fff">%s</strong>,</p>
                    <p style="color:#8892aa;font-size:14px;margin-bottom:20px">Konu: %s</p>
                    <div style="background:#22223b;border-left:4px solid #7928ca;border-radius:8px;padding:16px 20px;
                                color:#fff;font-size:15px;line-height:1.6">%s</div>
                    <p style="color:#666;font-size:12px;margin-top:32px">
                      Yanıt vermek için giriş sayfasındaki destek düğmesinden aynı konuda yeni bir mesaj gönderebilir
                      ya da hesabınız açıldığında "Taleplerim" sayfasından yazışmaya devam edebilirsiniz.</p>
                  </div>
                </body>
                </html>
                """.formatted(ticketId, displayName, subject, reply);
    }

    /**
     * Ban bildirimi: süre, sebep ve yöneticinin mesajı ayrı bölümlerde; itiraz yolu en altta.
     * Banlı kullanıcı site içi bildirimi göremez, tek kanal budur. Async; hata yalnız loglanır.
     */
    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    public void sendBanEmail(String toEmail, String displayName, boolean ipBan, String reason, String message,
                             LocalDateTime expiresAt, Long sanctionId, String countdownToken) {
        try {
            // Süreli banda canlı geri sayım görseli (BanCountdownController); süresizde yok.
            String countdownUrl = !banCountdownEnabled || expiresAt == null || sanctionId == null ? null
                    : baseUrl + "/api/public/ban-countdown/" + sanctionId + ".gif?t=" + countdownToken;
            sendHtmlEmail(toEmail, "Hesabınız yasaklandı",
                    buildBanHtml(HtmlUtils.htmlEscape(displayName), ipBan, expiresAt,
                            reason == null ? null : HtmlUtils.htmlEscape(reason),
                            message == null ? null : HtmlUtils.htmlEscape(message).replace("\n", "<br>"),
                            countdownUrl));
        } catch (RuntimeException e) {
            log.warn("Ban e-postası gönderilemedi. alici={}", toEmail, e);
        }
    }

    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    public void sendBanLiftedEmail(String toEmail, String displayName, String message) {
        try {
            sendHtmlEmail(toEmail, "Hesabınız aktif edildi", buildBanLiftedHtml(HtmlUtils.htmlEscape(displayName),
                    message == null ? null : HtmlUtils.htmlEscape(message).replace("\n", "<br>")));
        } catch (RuntimeException e) {
            log.warn("Ban kaldırma e-postası gönderilemedi. alici={}", toEmail, e);
        }
    }

    /** "YÖNETİCİNİN MESAJI" gibi başlık. CSS text-transform kullanılmaz: Gmail "i"yi "I" yapıyor. */
    private static String sectionLabel(String upperText) {
        return "<p style=\"color:#8892aa;font-size:13px;font-weight:700;margin:26px 0 8px;letter-spacing:1px\">"
                + upperText + "</p>";
    }

    private String buildBanHtml(String displayName, boolean ipBan, LocalDateTime expiresAt, String reason, String message,
                                String countdownUrl) {
        // Süre e-postada yalnız burada, büyük harflerle geçer.
        String endBlock = expiresAt == null
                ? """
                <div style="margin:24px 0;border:2px solid #ef4444;background:#2a1220;border-radius:14px;padding:22px 12px;text-align:center">
                  <div style="color:#fca5a5;font-size:13px;font-weight:700;letter-spacing:2px;margin-bottom:10px">CEZA SÜRESİ</div>
                  <div style="color:#ffffff;font-size:36px;font-weight:900;line-height:1.2">SÜRESİZ</div>
                </div>
                """
                : """
                <div style="margin:24px 0;border:2px solid #ef4444;background:#2a1220;border-radius:14px;padding:22px 12px;text-align:center">
                  <div style="color:#fca5a5;font-size:13px;font-weight:700;letter-spacing:2px;margin-bottom:10px">CEZANIZIN BİTİŞ TARİHİ</div>
                  <div style="color:#ffffff;font-size:36px;font-weight:900;line-height:1.2">%s</div>
                  <div style="color:#ffffff;font-size:24px;font-weight:800;margin-top:6px">SAAT %s</div>
                </div>
                """.formatted(expiresAt.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")),
                              expiresAt.format(DateTimeFormatter.ofPattern("HH:mm")));
        String countdownBlock = countdownUrl == null ? "" : """
                <div style="text-align:center;margin:0 0 24px">
                  <p style="color:#fff;font-size:16px;font-weight:700;margin:0 0 12px">CEZA SÜRENİZİN BİTMESİNE</p>
                  <img src="%s" width="520" alt=""
                       style="display:block;width:100%%;max-width:520px;height:auto;border:0;margin:0 auto;border-radius:12px">
                </div>
                """.formatted(countdownUrl);
        String row = "<tr><td style=\"color:#8892aa;font-size:14px;padding:10px 0;border-bottom:1px solid #2d2d5e;vertical-align:top\">%s</td>"
                + "<td style=\"color:#fff;font-size:14px;padding:10px 0 10px 12px;border-bottom:1px solid #2d2d5e;text-align:right\">%s</td></tr>";
        String table = row.formatted("Yaptırım", ipBan ? "Hesap ve IP yasağı" : "Hesap yasağı")
                + row.formatted("Sebep", reason == null ? "Belirtilmedi" : reason);
        String ipNote = ipBan
                ? "<p style=\"color:#ccc;font-size:14px;line-height:1.6\">Giriş yaptığınız IP adresleri de yasaklandı: "
                  + "bu adreslerden yeni hesap açılamaz ve başka hesaplarla giriş yapılamaz.</p>"
                : "";
        String messageBlock = message == null ? "" : sectionLabel("YÖNETİCİNİN MESAJI") + """
                <div style="background:#22223b;border-left:4px solid #ef4444;border-radius:8px;padding:16px 18px;
                            color:#fff;font-size:15px;line-height:1.6">%s</div>
                """.formatted(message);
        return """
                <!DOCTYPE html>
                <html>
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1"></head>
                <body style="font-family:Arial,sans-serif;background:#0e0e1a;color:#fff;padding:20px 10px;margin:0">
                  <div style="max-width:600px;margin:0 auto;background:#1a1a2e;border-radius:12px;padding:28px 22px">
                    <h1 style="color:#a78bfa;margin-bottom:4px;font-size:26px;font-weight:900">Film Platformu</h1>
                    <p style="color:#8892aa;font-size:13px;margin-bottom:28px">Yönetim ekibi</p>
                    <h2 style="color:#ef4444;margin-bottom:18px;font-size:22px">Hesabınız yasaklandı</h2>
                    <p style="color:#ccc;font-size:16px;margin-bottom:16px">Merhaba <strong style="color:#fff">%s</strong>,</p>
                    <p style="color:#ccc;font-size:15px;line-height:1.6;margin-bottom:0">
                      Topluluk kurallarımız gereği hesabınıza yaptırım uygulandı. Bu süre boyunca hesabınıza giriş yapamazsınız.</p>
                    %s
                    %s
                    <table style="width:100%%;border-collapse:collapse;margin-bottom:8px">%s</table>
                    %s
                    %s
                    <p style="color:#ccc;font-size:14px;line-height:1.6;margin-top:28px">
                      Bu kararın hatalı olduğunu düşünüyorsanız <a href="%s/login" style="color:#a78bfa">giriş sayfasındaki</a>
                      destek düğmesinden <strong style="color:#fff">Ban İtirazı</strong> seçerek itiraz edebilirsiniz.</p>
                  </div>
                </body>
                </html>
                """.formatted(displayName, endBlock, countdownBlock, table, ipNote, messageBlock, frontendUrl);
    }

    private String buildBanLiftedHtml(String displayName, String message) {
        String messageBlock = message == null ? "" : sectionLabel("YÖNETİCİNİN MESAJI") + """
                <div style="background:#22223b;border-left:4px solid #22c55e;border-radius:8px;padding:16px 18px;
                            color:#fff;font-size:15px;line-height:1.6">%s</div>
                """.formatted(message);
        return """
                <!DOCTYPE html>
                <html>
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1"></head>
                <body style="font-family:Arial,sans-serif;background:#0e0e1a;color:#fff;padding:20px 10px;margin:0">
                  <div style="max-width:600px;margin:0 auto;background:#1a1a2e;border-radius:12px;padding:28px 22px">
                    <h1 style="color:#a78bfa;margin-bottom:4px;font-size:26px;font-weight:900">Film Platformu</h1>
                    <p style="color:#8892aa;font-size:13px;margin-bottom:32px">Yönetim ekibi</p>
                    <h2 style="color:#22c55e;margin-bottom:20px;font-size:20px">Hesabınız aktif edildi</h2>
                    <p style="color:#ccc;font-size:16px;margin-bottom:16px">Merhaba <strong style="color:#fff">%s</strong>,</p>
                    <p style="color:#ccc;font-size:15px;line-height:1.6">
                      Hesabınızdaki yasak bir yönetici tarafından kaldırıldı ve hesabınız yeniden aktif edildi.</p>
                    %s
                    <div style="text-align:center;margin:32px 0 8px">
                      <a href="%s/login" style="display:inline-block;background:#7928ca;color:#fff;text-decoration:none;
                         font-weight:700;font-size:15px;padding:14px 32px;border-radius:10px">Giriş Yap</a>
                    </div>
                  </div>
                </body>
                </html>
                """.formatted(displayName, messageBlock, frontendUrl);
    }

    private void sendHtmlEmail(String to, String subject, String html) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(new InternetAddress(fromEmail, "Film Platformu", "UTF-8"));
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            try {
                mailSender.send(message);
            } catch (MailSendException first) {
                // Gmail ara sıra bağlantıyı geçici olarak reddediyor (421 / zaman aşımı).
                // Kullanıcıya hata göstermeden önce bir kez daha deniyoruz.
                log.warn("E-posta ilk denemede gönderilemedi, tekrar deneniyor. alici={} sebep={}",
                        to, first.getMessage());
                mailSender.send(message);
            }
        } catch (MessagingException | MailException | UnsupportedEncodingException e) {
            // Sebebi kaybetmeyelim: "mail gelmiyor" şikayetinin tek kanıtı bu log olabiliyor.
            log.error("E-posta gönderilemedi. alici={} konu={}", to, subject, e);
            throw new RuntimeException("E-posta gönderilemedi. SMTP ayarlarını kontrol edin.");
        }
    }

    private String buildVerificationHtml(String displayName, String code, long ttlMinutes) {
        return """
                <!DOCTYPE html>
                <html>
                <head><meta charset="UTF-8"></head>
                <body style="font-family:Arial,sans-serif;background:#0e0e1a;color:#fff;padding:40px;margin:0">
                  <div style="max-width:600px;margin:0 auto;background:#1a1a2e;border-radius:12px;padding:40px">
                    <h1 style="color:#a78bfa;margin-bottom:4px;font-size:26px;font-weight:900">🎬 Film Platformu</h1>
                    <p style="color:#8892aa;font-size:13px;margin-bottom:32px">Binlerce film ve dizi — tek platformda</p>
                    <h2 style="color:#fff;margin-bottom:20px;font-size:20px">E-posta Doğrulama</h2>
                    <p style="color:#ccc;font-size:16px">Merhaba <strong style="color:#fff">%s</strong>,</p>
                    <p style="color:#ccc;font-size:15px;margin-bottom:28px;line-height:1.6">
                      Film Platformu'na hoş geldiniz! Hesabınızı aktifleştirmek için<br>
                      aşağıdaki <strong style="color:#fff">6 haneli kodu</strong> uygulamaya girin:
                    </p>
                    <div style="text-align:center;margin:8px 0 32px">
                      <div style="display:inline-block;background:#22223b;border:2px solid #7928ca;
                                  border-radius:12px;padding:20px 40px">
                        <span style="font-size:42px;font-weight:900;letter-spacing:10px;color:#fff;font-family:monospace">%s</span>
                      </div>
                    </div>
                    <p style="color:#8892aa;font-size:14px;margin-bottom:8px">⏱ Bu kod <strong style="color:#ccc">%s dakika</strong> geçerlidir.</p>
                    <p style="color:#8892aa;font-size:14px">Bu hesabı siz oluşturmadıysanız bu e-postayı görmezden gelebilirsiniz.</p>
                    <hr style="border-color:#2d2d5e;margin:32px 0">
                    <p style="color:#555;font-size:12px">
                      <strong style="color:#a78bfa">Film Platformu</strong> — Türkiye'nin film ve dizi platformu.<br>
                      Tüm sorularınız için: <span style="color:#8892aa">destek@filmplatformu.com</span>
                    </p>
                  </div>
                </body>
                </html>
                """.formatted(displayName, code, ttlMinutes);
    }

    private String buildPasswordResetCodeHtml(String displayName, String code, long ttlMinutes) {
        return """
                <!DOCTYPE html>
                <html>
                <head><meta charset="UTF-8"></head>
                <body style="font-family:Arial,sans-serif;background:#0e0e1a;color:#fff;padding:40px;margin:0">
                  <div style="max-width:600px;margin:0 auto;background:#1a1a2e;border-radius:12px;padding:40px">
                    <h1 style="color:#a78bfa;margin-bottom:4px;font-size:26px;font-weight:900">Film Platformu</h1>
                    <p style="color:#8892aa;font-size:13px;margin-bottom:32px">Binlerce film ve dizi — tek platformda</p>
                    <h2 style="color:#fff;margin-bottom:20px;font-size:20px">Şifre Sıfırlama</h2>
                    <p style="color:#ccc;font-size:16px">Merhaba <strong style="color:#fff">%s</strong>,</p>
                    <p style="color:#ccc;font-size:15px;margin-bottom:28px;line-height:1.6">
                      Şifrenizi sıfırlamak için aşağıdaki <strong style="color:#fff">6 haneli kodu</strong> girin:
                    </p>
                    <div style="text-align:center;margin:8px 0 32px">
                      <div style="display:inline-block;background:#22223b;border:2px solid #7928ca;
                                  border-radius:12px;padding:20px 40px">
                        <span style="font-size:42px;font-weight:900;letter-spacing:10px;color:#fff;font-family:monospace">%s</span>
                      </div>
                    </div>
                    <p style="color:#8892aa;font-size:14px;margin-bottom:8px">⏱ Bu kod <strong style="color:#ccc">%s dakika</strong> geçerlidir.</p>
                    <p style="color:#8892aa;font-size:14px">Bu talebi siz yapmadıysanız bu e-postayı görmezden gelebilirsiniz.</p>
                    <hr style="border-color:#2d2d5e;margin:32px 0">
                    <p style="color:#555;font-size:12px"><strong style="color:#a78bfa">Film Platformu</strong></p>
                  </div>
                </body>
                </html>
                """.formatted(displayName, code, ttlMinutes);
    }

    private String buildPasswordResetHtml(String displayName, String resetUrl) {
        return """
                <!DOCTYPE html>
                <html>
                <head><meta charset="UTF-8"></head>
                <body style="font-family:Arial,sans-serif;background:#0e0e1a;color:#fff;padding:40px;margin:0">
                  <div style="max-width:600px;margin:0 auto;background:#1a1a2e;border-radius:12px;padding:40px">
                    <h1 style="color:#a78bfa;margin-bottom:8px;font-size:24px">Film Platformu</h1>
                    <h2 style="color:#fff;margin-bottom:24px;font-size:20px">Şifre Sıfırlama</h2>
                    <p style="color:#ccc;font-size:16px">Merhaba <strong style="color:#fff">%s</strong>,</p>
                    <p style="color:#ccc;font-size:16px">Şifrenizi sıfırlamak için aşağıdaki butona tıklayın:</p>
                    <div style="text-align:center;margin:32px 0">
                      <a href="%s"
                         style="background:#7928ca;color:#fff;padding:14px 36px;
                                text-decoration:none;border-radius:8px;font-size:16px;font-weight:bold;display:inline-block">
                        Şifremi Sıfırla
                      </a>
                    </div>
                    <p style="color:#8892aa;font-size:14px">Bu bağlantı <strong>1 saat</strong> geçerlidir.</p>
                    <p style="color:#8892aa;font-size:14px">Bu talebi siz yapmadıysanız bu e-postayı görmezden gelebilirsiniz.</p>
                    <hr style="border-color:#2d2d5e;margin:32px 0">
                    <p style="color:#555;font-size:12px;text-align:center">Film Platformu</p>
                  </div>
                </body>
                </html>
                """.formatted(displayName, resetUrl);
    }

    private static String formatTr(LocalDateTime moment) {
        return moment == null ? "-" : moment.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
    }

    private String buildLockedHtml(String displayName, String islem, String sebep, String acilisZamani) {
        return """
                <!DOCTYPE html>
                <html>
                <head><meta charset="UTF-8"></head>
                <body style="font-family:Arial,sans-serif;background:#0e0e1a;color:#fff;padding:40px;margin:0">
                  <div style="max-width:600px;margin:0 auto;background:#1a1a2e;border-radius:12px;padding:40px">
                    <h1 style="color:#a78bfa;margin-bottom:4px;font-size:26px;font-weight:900">Film Platformu</h1>
                    <p style="color:#8892aa;font-size:13px;margin-bottom:32px">Hesap güvenliği bildirimi</p>
                    <h2 style="color:#fff;margin-bottom:20px;font-size:20px">%s geçici olarak kilitlendi</h2>
                    <p style="color:#ccc;font-size:16px">Merhaba <strong style="color:#fff">%s</strong>,</p>
                    <p style="color:#ccc;font-size:15px;line-height:1.6;margin-bottom:24px">%s
                      Hesabınızı korumak için bu işlem <strong style="color:#fff">24 saatliğine</strong> kapatıldı.</p>
                    <div style="background:#22223b;border-left:4px solid #7928ca;border-radius:8px;padding:16px 20px;margin-bottom:28px">
                      <p style="color:#8892aa;font-size:13px;margin:0 0 6px">Tekrar deneyebileceğiniz zaman</p>
                      <p style="color:#fff;font-size:18px;font-weight:700;margin:0">%s</p>
                    </div>
                    <p style="color:#ccc;font-size:15px;line-height:1.6;margin-bottom:8px">
                      Bu işlemi <strong style="color:#fff">siz yapmadıysanız</strong>, hesabınızı ele geçirmeye
                      yönelik bir deneme olabilir. Şifrenizi değiştirmenizi öneririz.</p>
                    <p style="color:#666;font-size:12px;margin-top:32px">
                      Bu otomatik bir bildirimdir, lütfen yanıtlamayın.</p>
                  </div>
                </body>
                </html>
                """.formatted(islem, displayName, sebep, acilisZamani);
    }

    private String buildLoginAlertHtml(String displayName, String when, String ip,
                                       String location, String device, boolean newDevice) {
        String rozet = newDevice
                ? "<div style=\"background:#3a2a00;border:1px solid #a97c00;border-radius:8px;padding:12px 16px;margin-bottom:24px\">"
                  + "<span style=\"color:#ffc53d;font-size:14px;font-weight:700\">Bu cihazı daha önce görmedik</span></div>"
                : "";

        return """
                <!DOCTYPE html>
                <html>
                <head><meta charset="UTF-8"></head>
                <body style="font-family:Arial,sans-serif;background:#0e0e1a;color:#fff;padding:40px;margin:0">
                  <div style="max-width:600px;margin:0 auto;background:#1a1a2e;border-radius:12px;padding:40px">
                    <h1 style="color:#a78bfa;margin-bottom:4px;font-size:26px;font-weight:900">Film Platformu</h1>
                    <p style="color:#8892aa;font-size:13px;margin-bottom:32px">Hesap güvenliği bildirimi</p>
                    <h2 style="color:#fff;margin-bottom:20px;font-size:20px">Hesabınıza giriş yapıldı</h2>
                    <p style="color:#ccc;font-size:16px;margin-bottom:24px">Merhaba <strong style="color:#fff">%s</strong>,</p>
                    %s
                    <table style="width:100%%;border-collapse:collapse;margin-bottom:28px">
                      <tr><td style="color:#8892aa;font-size:14px;padding:10px 0;border-bottom:1px solid #2d2d5e">Zaman</td>
                          <td style="color:#fff;font-size:14px;padding:10px 0;border-bottom:1px solid #2d2d5e;text-align:right">%s</td></tr>
                      <tr><td style="color:#8892aa;font-size:14px;padding:10px 0;border-bottom:1px solid #2d2d5e">Konum</td>
                          <td style="color:#fff;font-size:14px;padding:10px 0;border-bottom:1px solid #2d2d5e;text-align:right">%s</td></tr>
                      <tr><td style="color:#8892aa;font-size:14px;padding:10px 0;border-bottom:1px solid #2d2d5e">IP adresi</td>
                          <td style="color:#fff;font-size:14px;padding:10px 0;border-bottom:1px solid #2d2d5e;text-align:right">%s</td></tr>
                      <tr><td style="color:#8892aa;font-size:14px;padding:10px 0">Cihaz</td>
                          <td style="color:#fff;font-size:14px;padding:10px 0;text-align:right">%s</td></tr>
                    </table>
                    <p style="color:#ccc;font-size:15px;line-height:1.6">
                      Bu giriş <strong style="color:#fff">size aitse</strong> yapmanız gereken bir şey yok.
                      Değilse hemen şifrenizi değiştirin.</p>
                    <p style="color:#666;font-size:12px;margin-top:32px">
                      Konum bilgisi IP adresine göre tahmin edilir; şehir bilgisi her zaman kesin değildir.</p>
                  </div>
                </body>
                </html>
                """.formatted(displayName, rozet, when, location, ip, device);
    }
}
