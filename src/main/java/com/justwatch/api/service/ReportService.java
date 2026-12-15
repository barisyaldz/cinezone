package com.justwatch.api.service;

import com.justwatch.api.model.AuditAction;
import com.justwatch.api.model.AuditTarget;
import static com.justwatch.api.service.AuditService.detail;

import com.justwatch.api.exception.ForbiddenException;
import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.dto.ReportDto;
import com.justwatch.api.model.Message;
import com.justwatch.api.model.Report;
import com.justwatch.api.model.User;
import com.justwatch.api.model.VideoComment;
import com.justwatch.api.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class ReportService {

    private final ReportRepository reportRepository;
    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final VideoCommentRepository videoCommentRepository;
    private final VideoRepository videoRepository;
    private final MessageRepository messageRepository;
    private final AuditService auditService;
    private final ActionThrottleService actionThrottleService;

    public ReportService(ReportRepository reportRepository,
                         NotificationService notificationService,
                         UserRepository userRepository,
                         VideoCommentRepository videoCommentRepository,
                         VideoRepository videoRepository,
                         MessageRepository messageRepository,
                         AuditService auditService,
                         ActionThrottleService actionThrottleService) {
        this.reportRepository = reportRepository;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
        this.videoCommentRepository = videoCommentRepository;
        this.videoRepository = videoRepository;
        this.messageRepository = messageRepository;
        this.auditService = auditService;
        this.actionThrottleService = actionThrottleService;
    }

    /**
     * Film, yorum veya özel mesaj bildirimi. Özel mesajı yalnızca ALICISI bildirebilir:
     * aksi hâlde herkes başkalarının mesaj içeriğini bildirim önizlemesiyle adminlere taşıyabilirdi.
     * Yorum ve mesaj bildirimlerinde bildirilen kişi kaydedilir; admin onun profiline gidebilir.
     */
    @Transactional
    public void submit(Long reporterId, String reporterEmail, String type, Long targetId, String message) {
        Target target = resolve(reporterId, type, targetId);
        // Her şikâyet tüm yöneticilere bildirim gönderir: aynı içerik incelenirken yeniden bildirilemez.
        if (reportRepository.existsByReporterIdAndTypeAndTargetIdAndStatus(reporterId, type, targetId, "PENDING")) {
            throw new IllegalArgumentException("Bunu zaten bildirdiniz. Yöneticiler inceliyor; sonuç size bildirilecek.");
        }
        actionThrottleService.take(ActionThrottleService.Action.REPORT, reporterId);

        Report report = new Report();
        report.setReporterId(reporterId);
        report.setReporterEmail(reporterEmail);
        report.setType(type);
        report.setTargetId(targetId);
        report.setTargetPreview(target.preview());
        report.setLink(target.link());
        report.setReportedUserId(target.reportedUserId());
        report.setMessage(message);
        reportRepository.save(report);

        String contentType   = typeLabel(type);
        String notifTitle    = contentType + " Bildirimi";
        String preview       = target.preview();
        String previewSnippet = preview != null ? preview.substring(0, Math.min(80, preview.length())) : "";
        String notifMsg = String.format(
            "%s tarafından bildirim.\n%s: \"%s\"\nMesaj: %s",
            reporterEmail, contentType, previewSnippet,
            message.substring(0, Math.min(150, message.length()))
        );
        // Mesaj bildiriminde içerik sayfası yok: bildirim, gönderenin profiline götürür.
        String link = target.link() != null ? target.link()
                : target.reportedUserId() != null ? "/users/" + target.reportedUserId() : null;
        // Rolü DB'de filtrele ve sadece id çek: tüm kullanıcı tablosunu belleğe almaya gerek yok.
        for (Long adminId : userRepository.findIdsByRoleIn(List.of("ADMIN", "SUPERADMIN"))) {
            notificationService.create(adminId, "REPORT_NEW", notifTitle, notifMsg, report.getId(), link);
        }
    }

    /** Bildirilen içeriğin önizlemesi, bağlantısı ve sahibi. İçerik silinmişse bildirim yine kaydedilir. */
    private Target resolve(Long reporterId, String type, Long targetId) {
        switch (type) {
            case "VIDEO" -> {
                String title = videoRepository.findById(targetId).map(v -> v.getTitle()).orElse("(Film bulunamadı)");
                return new Target(title, "/movies/" + targetId, null);
            }
            case "COMMENT" -> {
                Optional<VideoComment> c = videoCommentRepository.findById(targetId);
                return c.map(v -> new Target(truncate(v.getComment(), 100), "/movies/" + v.getVideoId(), v.getUserId()))
                        .orElse(new Target("(Yorum bulunamadı)", null, null));
            }
            case "MESSAGE" -> {
                Message m = messageRepository.findById(targetId)
                        .orElseThrow(() -> new NotFoundException("Mesaj bulunamadı."));
                if (!m.getReceiverId().equals(reporterId)) {
                    throw new ForbiddenException("Yalnızca size gönderilen mesajları bildirebilirsiniz.");
                }
                return new Target(truncate(m.getContent(), 100), null, m.getSenderId());
            }
            default -> throw new IllegalArgumentException("Geçersiz bildirim türü.");
        }
    }

    private static String truncate(String s, int max) {
        return s == null ? null : s.substring(0, Math.min(max, s.length()));
    }

    private static String typeLabel(String type) {
        return switch (type) {
            case "COMMENT" -> "Yorum";
            case "MESSAGE" -> "Mesaj";
            default -> "Film";
        };
    }

    public Page<ReportDto> list(String status, int page, int size) {
        PageRequest pr = PageRequest.of(Math.max(page, 0), Math.min(size, 50));
        Page<Report> reports = (status != null && !status.isBlank())
                ? reportRepository.findByStatusOrderByCreatedAtDesc(status, pr)
                : reportRepository.findAllByOrderByCreatedAtDesc(pr);
        Map<Long, String> names = reportedNames(reports.getContent());
        return reports.map(r -> toDto(r, names));
    }

    /** Sayfadaki bildirilen kullanıcıların adları: tek sorgu. */
    private Map<Long, String> reportedNames(List<Report> reports) {
        Set<Long> ids = new HashSet<>();
        for (Report r : reports) if (r.getReportedUserId() != null) ids.add(r.getReportedUserId());
        Map<Long, String> out = new HashMap<>();
        if (!ids.isEmpty()) {
            for (User u : userRepository.findAllById(ids)) out.put(u.getId(), u.getDisplayName());
        }
        return out;
    }

    public long pendingCount() {
        return reportRepository.countByStatus("PENDING");
    }

    @Transactional
    public ReportDto resolve(Long adminId, String adminEmail, Long reportId, String responseMessage) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new NotFoundException("Bildirim bulunamadı."));

        if ("RESOLVED".equals(report.getStatus())) {
            throw new RuntimeException("Bu bildirim zaten çözülmüş");
        }

        report.setStatus("RESOLVED");
        report.setResolvedById(adminId);
        report.setResolvedByEmail(adminEmail);
        report.setResponseMessage(responseMessage);
        report.setResolvedAt(LocalDateTime.now());
        reportRepository.save(report);

        auditService.record(AuditAction.REPORT_RESOLVE,
                AuditTarget.of("REPORT", reportId, typeLabel(report.getType()) + " şikâyeti: " + report.getTargetPreview())
                        .about(report.getReportedUserId()),
                detail("Şikâyet eden", report.getReporterEmail()), detail("Şikâyet", report.getMessage()),
                detail("Yanıt", responseMessage));

        // Notify reporter
        String typeLabel = typeLabel(report.getType()).toLowerCase(Locale.forLanguageTag("tr"));
        notificationService.create(
                report.getReporterId(),
                "REPORT_RESOLVED",
                "Bildiriminiz Yanıtlandı",
                "\"" + report.getTargetPreview() + "\" hakkındaki " + typeLabel + " bildiriminiz incelendi. Yanıt: " + responseMessage,
                reportId
        );

        return toDto(report, reportedNames(List.of(report)));
    }

    private ReportDto toDto(Report r, Map<Long, String> reportedNames) {
        ReportDto dto = new ReportDto(r.getId(), r.getReporterEmail(), r.getType(), r.getTargetId(),
                r.getTargetPreview(), r.getLink(), r.getMessage(), r.getStatus(),
                r.getResolvedByEmail(), r.getResponseMessage(),
                r.getCreatedAt(), r.getResolvedAt());
        dto.setReportedUserId(r.getReportedUserId());
        dto.setReportedUserName(r.getReportedUserId() == null ? null : reportedNames.get(r.getReportedUserId()));
        return dto;
    }

    private record Target(String preview, String link, Long reportedUserId) {}
}
