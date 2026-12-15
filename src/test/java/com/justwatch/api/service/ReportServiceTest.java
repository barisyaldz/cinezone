package com.justwatch.api.service;

import com.justwatch.api.dto.ReportDto;
import com.justwatch.api.model.Report;
import com.justwatch.api.repository.ReportRepository;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.VideoCommentRepository;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * İçerik bildirimi (şikayet).
 *
 * Kritik noktalar:
 *  - Bildirim TÜM yöneticilere gitmeli; yönetici süzmesi DB'de yapılmalı,
 *    kullanıcı tablosunun tamamı belleğe alınmamalı.
 *  - Bildirilen içerik silinmiş olabilir; önizleme/bağlantı üretimi bu
 *    durumda patlamamalı, bildirimin kendisi yine kaydedilmeli.
 *  - Aynı bildirim iki kez çözülememeli (mükerrer yanıt bildirimi gitmesin).
 */
@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock private ReportRepository reportRepository;
    @Mock private NotificationService notificationService;
    @Mock private UserRepository userRepository;
    @Mock private VideoCommentRepository videoCommentRepository;
    @Mock private VideoRepository videoRepository;
    @Mock private com.justwatch.api.repository.MessageRepository messageRepository;

    @Mock private AuditService auditService;
    @Mock private ActionThrottleService actionThrottleService;
    @InjectMocks private ReportService reportService;

    @Nested
    @DisplayName("submit()")
    class Submit {

        @Test
        @DisplayName("film bildiriminde önizleme film adı, bağlantı film sayfasıdır")
        void videoReportUsesTitleAndMovieLink() {
            when(videoRepository.findById(42L)).thenReturn(Optional.of(Fixtures.video(42L, "Matrix")));
            when(userRepository.findIdsByRoleIn(anyList())).thenReturn(List.of());

            reportService.submit(7L, "u@test.local", "VIDEO", 42L, "uygunsuz");

            ArgumentCaptor<Report> saved = ArgumentCaptor.forClass(Report.class);
            verify(reportRepository).save(saved.capture());
            assertThat(saved.getValue().getTargetPreview()).isEqualTo("Matrix");
            assertThat(saved.getValue().getLink()).isEqualTo("/movies/42");
            assertThat(saved.getValue().getType()).isEqualTo("VIDEO");
            assertThat(saved.getValue().getReporterId()).isEqualTo(7L);
        }

        @Test
        @DisplayName("yorum bildiriminde bağlantı, yorumun ait olduğu filme gider")
        void commentReportLinksToTheParentMovie() {
            when(videoCommentRepository.findById(9L))
                    .thenReturn(Optional.of(Fixtures.comment(9L, 3L, 42L, "kötü yorum")));
            when(userRepository.findIdsByRoleIn(anyList())).thenReturn(List.of());

            reportService.submit(7L, "u@test.local", "COMMENT", 9L, "hakaret");

            ArgumentCaptor<Report> saved = ArgumentCaptor.forClass(Report.class);
            verify(reportRepository).save(saved.capture());
            assertThat(saved.getValue().getTargetPreview()).isEqualTo("kötü yorum");
            assertThat(saved.getValue().getLink()).isEqualTo("/movies/42");
        }

        @Test
        @DisplayName("uzun yorum önizlemesi 100 karakterde kesilir")
        void commentPreviewIsTruncated() {
            when(videoCommentRepository.findById(9L))
                    .thenReturn(Optional.of(Fixtures.comment(9L, 3L, 42L, "x".repeat(250))));
            when(userRepository.findIdsByRoleIn(anyList())).thenReturn(List.of());

            reportService.submit(7L, "u@test.local", "COMMENT", 9L, "hakaret");

            ArgumentCaptor<Report> saved = ArgumentCaptor.forClass(Report.class);
            verify(reportRepository).save(saved.capture());
            assertThat(saved.getValue().getTargetPreview()).hasSize(100);
        }

        @Test
        @DisplayName("bildirilen içerik silinmişse bildirim yine kaydedilir, uç patlamaz")
        void missingTargetStillRecordsTheReport() {
            when(videoRepository.findById(404L)).thenReturn(Optional.empty());
            when(userRepository.findIdsByRoleIn(anyList())).thenReturn(List.of());

            reportService.submit(7L, "u@test.local", "VIDEO", 404L, "uygunsuz");

            ArgumentCaptor<Report> saved = ArgumentCaptor.forClass(Report.class);
            verify(reportRepository).save(saved.capture());
            assertThat(saved.getValue().getTargetPreview()).isEqualTo("(Film bulunamadı)");
        }

        @Test
        @DisplayName("silinmiş yorum bildiriminde bağlantı null kalır, kırık adres üretilmez")
        void missingCommentProducesNoLink() {
            when(videoCommentRepository.findById(404L)).thenReturn(Optional.empty());
            when(userRepository.findIdsByRoleIn(anyList())).thenReturn(List.of());

            reportService.submit(7L, "u@test.local", "COMMENT", 404L, "hakaret");

            ArgumentCaptor<Report> saved = ArgumentCaptor.forClass(Report.class);
            verify(reportRepository).save(saved.capture());
            assertThat(saved.getValue().getLink()).isNull();
            assertThat(saved.getValue().getTargetPreview()).isEqualTo("(Yorum bulunamadı)");
        }

        @Test
        @DisplayName("bildirim TÜM yöneticilere gönderilir")
        void everyAdminIsNotified() {
            when(videoRepository.findById(42L)).thenReturn(Optional.of(Fixtures.video(42L, "Matrix")));
            when(userRepository.findIdsByRoleIn(anyList())).thenReturn(List.of(1L, 2L, 3L));

            reportService.submit(7L, "u@test.local", "VIDEO", 42L, "uygunsuz");

            verify(notificationService).create(eq(1L), eq("REPORT_NEW"), anyString(), anyString(), any(), anyString());
            verify(notificationService).create(eq(2L), eq("REPORT_NEW"), anyString(), anyString(), any(), anyString());
            verify(notificationService).create(eq(3L), eq("REPORT_NEW"), anyString(), anyString(), any(), anyString());
            verifyNoMoreInteractions(notificationService);
        }

        @Test
        @DisplayName("REGRESYON: yönetici süzmesi DB'de yapılır, kullanıcı tablosu belleğe alınmaz")
        void adminLookupIsFilteredInTheDatabase() {
            when(videoRepository.findById(42L)).thenReturn(Optional.of(Fixtures.video(42L, "Matrix")));
            when(userRepository.findIdsByRoleIn(anyList())).thenReturn(List.of());

            reportService.submit(7L, "u@test.local", "VIDEO", 42L, "uygunsuz");

            ArgumentCaptor<List<String>> roles = ArgumentCaptor.forClass(List.class);
            verify(userRepository).findIdsByRoleIn(roles.capture());
            assertThat(roles.getValue()).containsExactlyInAnyOrder("ADMIN", "SUPERADMIN");
            verify(userRepository, never()).findAll();
        }

        @Test
        @DisplayName("çok uzun şikayet metni bildirimde 150 karaktere kırpılır")
        void longReporterMessageIsTruncatedInTheNotification() {
            when(videoRepository.findById(42L)).thenReturn(Optional.of(Fixtures.video(42L, "Matrix")));
            when(userRepository.findIdsByRoleIn(anyList())).thenReturn(List.of(1L));

            reportService.submit(7L, "u@test.local", "VIDEO", 42L, "z".repeat(500));

            ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
            verify(notificationService).create(anyLong(), anyString(), anyString(), body.capture(), any(), anyString());
            assertThat(body.getValue()).contains("z".repeat(150)).doesNotContain("z".repeat(151));
        }

        @Test
        @DisplayName("mesajı alıcısı bildirebilir: gönderen 'bildirilen kişi' olur, adminler onun profiline yönlenir")
        void receiverCanReportAMessage() {
            when(messageRepository.findById(30L)).thenReturn(Optional.of(
                    Fixtures.message(30L, 3L, 7L, "hakaret içeren mesaj", java.time.LocalDateTime.now())));
            when(userRepository.findIdsByRoleIn(anyList())).thenReturn(List.of(1L));

            reportService.submit(7L, "u@test.local", "MESSAGE", 30L, "bana hakaret etti");

            ArgumentCaptor<Report> saved = ArgumentCaptor.forClass(Report.class);
            verify(reportRepository).save(saved.capture());
            assertThat(saved.getValue().getReportedUserId()).isEqualTo(3L);
            assertThat(saved.getValue().getTargetPreview()).isEqualTo("hakaret içeren mesaj");
            assertThat(saved.getValue().getLink()).isNull();
            verify(notificationService).create(eq(1L), eq("REPORT_NEW"), eq("Mesaj Bildirimi"), anyString(), any(), eq("/users/3"));
        }

        @Test
        @DisplayName("YETKI: başkasının mesajı bildirilemez (içerik adminlere taşınamaz)")
        void onlyTheReceiverCanReportAMessage() {
            when(messageRepository.findById(30L)).thenReturn(Optional.of(
                    Fixtures.message(30L, 3L, 8L, "özel mesaj", java.time.LocalDateTime.now())));

            assertThatThrownBy(() -> reportService.submit(7L, "u@test.local", "MESSAGE", 30L, "bildiriyorum"))
                    .isInstanceOf(com.justwatch.api.exception.ForbiddenException.class);
            // Gönderen de kendi mesajını bildiremez.
            assertThatThrownBy(() -> reportService.submit(3L, "s@test.local", "MESSAGE", 30L, "bildiriyorum"))
                    .isInstanceOf(com.justwatch.api.exception.ForbiddenException.class);

            verify(reportRepository, never()).save(any());
            verifyNoInteractions(notificationService);
        }

        @Test
        @DisplayName("yorum bildiriminde yorum sahibi 'bildirilen kişi' olarak kaydedilir")
        void commentReportRecordsTheAuthor() {
            when(videoCommentRepository.findById(9L))
                    .thenReturn(Optional.of(Fixtures.comment(9L, 3L, 42L, "kötü yorum")));
            when(userRepository.findIdsByRoleIn(anyList())).thenReturn(List.of());

            reportService.submit(7L, "u@test.local", "COMMENT", 9L, "hakaret");

            ArgumentCaptor<Report> saved = ArgumentCaptor.forClass(Report.class);
            verify(reportRepository).save(saved.capture());
            assertThat(saved.getValue().getReportedUserId()).isEqualTo(3L);
        }

        @Test
        @DisplayName("bildirim başlığı içerik türüne göre değişir")
        void notificationTitleReflectsContentType() {
            when(videoCommentRepository.findById(9L))
                    .thenReturn(Optional.of(Fixtures.comment(9L, 3L, 42L, "kötü yorum")));
            when(userRepository.findIdsByRoleIn(anyList())).thenReturn(List.of(1L));

            reportService.submit(7L, "u@test.local", "COMMENT", 9L, "hakaret");

            verify(notificationService).create(anyLong(), anyString(), eq("Yorum Bildirimi"), anyString(), any(), anyString());
        }
    }

    @Nested
    @DisplayName("list()")
    class ListReports {

        @Test
        @DisplayName("istemci ne isterse istesin sayfa boyutu 50 ile sınırlanır")
        void pageSizeIsCapped() {
            when(reportRepository.findAllByOrderByCreatedAtDesc(any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));

            reportService.list(null, 0, 5000);

            ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
            verify(reportRepository).findAllByOrderByCreatedAtDesc(pageable.capture());
            assertThat(pageable.getValue().getPageSize()).isEqualTo(50);
        }

        @Test
        @DisplayName("negatif sayfa numarası 0'a çekilir")
        void negativePageIsClamped() {
            when(reportRepository.findAllByOrderByCreatedAtDesc(any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));

            reportService.list("  ", -5, 20);

            ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
            verify(reportRepository).findAllByOrderByCreatedAtDesc(pageable.capture());
            assertThat(pageable.getValue().getPageNumber()).isZero();
        }

        @Test
        @DisplayName("durum verilirse süzülmüş sorgu, verilmezse tümü sorgusu kullanılır")
        void statusChoosesTheQuery() {
            when(reportRepository.findByStatusOrderByCreatedAtDesc(eq("PENDING"), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(Fixtures.report(1L, 7L, "VIDEO", 42L, "PENDING"))));

            Page<ReportDto> page = reportService.list("PENDING", 0, 20);

            assertThat(page.getContent()).singleElement()
                    .extracting(ReportDto::getStatus).isEqualTo("PENDING");
            verify(reportRepository, never()).findAllByOrderByCreatedAtDesc(any());
        }

        @Test
        @DisplayName("bekleyen bildirim sayısı DB'de sayılır")
        void pendingCountIsCountedInTheDatabase() {
            when(reportRepository.countByStatus("PENDING")).thenReturn(6L);

            assertThat(reportService.pendingCount()).isEqualTo(6L);
            verify(reportRepository, never()).findAllByOrderByCreatedAtDesc(any());
        }
    }

    @Nested
    @DisplayName("resolve()")
    class Resolve {

        @Test
        @DisplayName("çözülen bildirime yöneticinin kimliği ve yanıtı işlenir")
        void resolutionRecordsWhoAnsweredAndWhat() {
            Report report = Fixtures.report(1L, 7L, "VIDEO", 42L, "PENDING");
            when(reportRepository.findById(1L)).thenReturn(Optional.of(report));

            ReportDto dto = reportService.resolve(2L, "admin@test.local", 1L, "gerekli işlem yapıldı");

            assertThat(report.getStatus()).isEqualTo("RESOLVED");
            assertThat(report.getResolvedById()).isEqualTo(2L);
            assertThat(report.getResolvedByEmail()).isEqualTo("admin@test.local");
            assertThat(report.getResponseMessage()).isEqualTo("gerekli işlem yapıldı");
            assertThat(report.getResolvedAt()).isNotNull();
            assertThat(dto.getStatus()).isEqualTo("RESOLVED");
        }

        @Test
        @DisplayName("bildirimi açan kullanıcıya yanıt bildirimi gönderilir")
        void reporterIsNotifiedOfTheAnswer() {
            Report report = Fixtures.report(1L, 7L, "COMMENT", 9L, "PENDING");
            when(reportRepository.findById(1L)).thenReturn(Optional.of(report));

            reportService.resolve(2L, "admin@test.local", 1L, "yorum kaldırıldı");

            verify(notificationService).create(
                    eq(7L), eq("REPORT_RESOLVED"), anyString(), contains("yorum kaldırıldı"), eq(1L));
        }

        @Test
        @DisplayName("aynı bildirim ikinci kez çözülemez (mükerrer yanıt bildirimi gitmez)")
        void alreadyResolvedReportCannotBeResolvedAgain() {
            Report report = Fixtures.report(1L, 7L, "VIDEO", 42L, "RESOLVED");
            when(reportRepository.findById(1L)).thenReturn(Optional.of(report));

            assertThatThrownBy(() -> reportService.resolve(2L, "admin@test.local", 1L, "tekrar"))
                    .isInstanceOf(RuntimeException.class);

            verify(reportRepository, never()).save(any());
            verifyNoInteractions(notificationService);
        }

        @Test
        @DisplayName("var olmayan bildirim çözülemez")
        void unknownReportThrows() {
            when(reportRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> reportService.resolve(2L, "admin@test.local", 404L, "yanit"))
                    .isInstanceOf(RuntimeException.class);

            verify(reportRepository, never()).save(any());
            verifyNoInteractions(notificationService);
        }
    }
}
