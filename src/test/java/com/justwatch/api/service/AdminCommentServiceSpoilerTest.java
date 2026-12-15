package com.justwatch.api.service;

import com.justwatch.api.exception.NotFoundException;
import com.justwatch.api.model.VideoComment;
import com.justwatch.api.repository.UserRepository;
import com.justwatch.api.repository.VideoCommentRepository;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Yorumu spoiler olarak işaretleme: yorum sahibi bilgilendirilir, işlem tekrarlanınca bildirim yinelenmez. */
@ExtendWith(MockitoExtension.class)
class AdminCommentServiceSpoilerTest {

    @Mock private VideoCommentRepository videoCommentRepository;
    @Mock private UserRepository userRepository;
    @Mock private VideoRepository videoRepository;
    @Mock private NotificationService notificationService;
    @Mock private AuditService auditService;
    @InjectMocks private AdminCommentService service;

    private static final long ADMIN = 2L;
    private static final long AUTHOR = 7L;

    @Test
    @DisplayName("işaretlenen yorum spoiler olur, yazarına film sayfasına bağlantılı uyarı gider")
    void markingNotifiesTheAuthor() {
        VideoComment c = Fixtures.comment(9L, AUTHOR, 42L, "Sonunda Neo ölüyor");
        when(videoCommentRepository.findById(9L)).thenReturn(Optional.of(c));
        when(videoRepository.findById(42L)).thenReturn(Optional.of(Fixtures.video(42L, "Matrix")));

        assertThat(service.setSpoiler(ADMIN, 9L, true)).isTrue();

        assertThat(c.isSpoiler()).isTrue();
        assertThat(c.getSpoilerMarkedBy()).isEqualTo(ADMIN);
        verify(videoCommentRepository).save(c);
        verify(notificationService).create(eq(AUTHOR), eq("COMMENT_SPOILER"), eq("Yorumun spoiler içeriyor"),
                argThat(m -> m.contains("Matrix") && m.contains("dikkat")), eq(9L), eq("/movies/42"));
    }

    @Test
    @DisplayName("zaten spoiler olan yorumu tekrar işaretlemek bildirim yinelemez")
    void markingTwiceDoesNotNotifyAgain() {
        VideoComment c = Fixtures.comment(9L, AUTHOR, 42L, "metin");
        c.setSpoiler(true);
        when(videoCommentRepository.findById(9L)).thenReturn(Optional.of(c));

        service.setSpoiler(ADMIN, 9L, true);

        verify(videoCommentRepository, never()).save(any());
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("işareti kaldırmak bildirim göndermez")
    void unmarkingIsSilent() {
        VideoComment c = Fixtures.comment(9L, AUTHOR, 42L, "metin");
        c.setSpoiler(true);
        c.setSpoilerMarkedBy(ADMIN);
        when(videoCommentRepository.findById(9L)).thenReturn(Optional.of(c));

        assertThat(service.setSpoiler(ADMIN, 9L, false)).isFalse();

        assertThat(c.isSpoiler()).isFalse();
        assertThat(c.getSpoilerMarkedBy()).isNull();
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("admin kendi yorumunu işaretlerse kendine bildirim gitmez")
    void ownCommentDoesNotNotifySelf() {
        VideoComment c = Fixtures.comment(9L, ADMIN, 42L, "metin");
        when(videoCommentRepository.findById(9L)).thenReturn(Optional.of(c));

        service.setSpoiler(ADMIN, 9L, true);

        assertThat(c.isSpoiler()).isTrue();
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("olmayan yorum 404")
    void unknownComment() {
        when(videoCommentRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setSpoiler(ADMIN, 404L, true)).isInstanceOf(NotFoundException.class);
    }
}
