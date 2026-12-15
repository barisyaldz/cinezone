package com.justwatch.api.service;

import com.justwatch.api.model.VideoComment;
import com.justwatch.api.repository.VideoCommentRepository;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Yorum sahipliği ve yapısal kurallar.
 *
 * Sahiplik kontrolleri (başkasının yorumunu düzenleme/silme) sessiz güvenlik
 * açıklarıdır: kod çalışır, sadece yanlış kişiye izin verir.
 */
@ExtendWith(MockitoExtension.class)
class VideoCommentServiceTest {

    @Mock private VideoCommentRepository videoCommentRepository;
    @Mock private WatchGateService watchGateService;
    @Mock private ModerationService moderationService;
    @Spy private CommentQualityClassifier qualityClassifier = new RuleBasedCommentQualityClassifier();
    @Mock private CommentRemovalService commentRemovalService;
    @Mock private com.justwatch.api.repository.CommentLikeRepository commentLikeRepository;
    @Mock private com.justwatch.api.repository.VideoRepository videoRepository;
    @Mock private ActionThrottleService actionThrottleService;
    @InjectMocks private VideoCommentService videoCommentService;

    private static final long OWNER = 1L;
    private static final long INTRUDER = 2L;
    private static final long VIDEO = 100L;
    private static final long COMMENT = 500L;

    // ------------------------------------------------------------- addComment

    @Test
    @DisplayName("bir filme en fazla 2 ana yorum yazılır")
    void atMostTwoRootCommentsPerVideoPerUser() {
        when(videoCommentRepository.countByUserIdAndVideoIdAndParentIdIsNull(OWNER, VIDEO)).thenReturn(2L);

        assertThatThrownBy(() -> videoCommentService.addComment(OWNER, VIDEO, "üçüncü yorum"))
                .hasMessageContaining("en fazla 2 yorum");

        verify(videoCommentRepository, never()).save(any());
    }

    @Test
    @DisplayName("ikinci ana yorum hâlâ yazılabilir")
    void secondRootCommentIsAllowed() {
        when(videoCommentRepository.countByUserIdAndVideoIdAndParentIdIsNull(OWNER, VIDEO)).thenReturn(1L);
        when(videoCommentRepository.save(any(VideoComment.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(videoCommentService.addComment(OWNER, VIDEO, "ikinci düşüncem").getComment())
                .isEqualTo("ikinci düşüncem");
    }

    @Test
    @DisplayName("20 dk izlenmeden yorum yazılamaz; kayıt yapılmaz")
    void commentRequiresWatchTime() {
        doThrow(new com.justwatch.api.exception.ForbiddenException("en az 20 dk izlemelisin"))
                .when(watchGateService).requireInteraction(OWNER, VIDEO, "Yorum yapmak");

        assertThatThrownBy(() -> videoCommentService.addComment(OWNER, VIDEO, "harika film"))
                .hasMessageContaining("20 dk");

        verify(videoCommentRepository, never()).save(any());
    }

    @Test
    @DisplayName("gereksiz yorum yayınlanır ama işaretlenir (göreve sayılmaz)")
    void lowQualityCommentIsFlagged() {
        when(videoCommentRepository.save(any(VideoComment.class))).thenAnswer(i -> i.getArgument(0));

        VideoComment spam = videoCommentService.addComment(OWNER, VIDEO, "aaaaaaa");
        VideoComment real = videoCommentService.addComment(OWNER, VIDEO, "Sonu çok etkileyiciydi");

        assertThat(spam.getLowQuality()).isTrue();
        assertThat(spam.getQualitySource()).isEqualTo("rules-v1");
        assertThat(real.getLowQuality()).isFalse();
    }

    @Test
    @DisplayName("yorum metni baştaki/sondaki boşluklardan arındırılarak kaydedilir")
    void trimsCommentText() {
        when(videoCommentRepository.save(any(VideoComment.class))).thenAnswer(i -> i.getArgument(0));

        VideoComment saved = videoCommentService.addComment(OWNER, VIDEO, "   bosluklu   ");

        assertThat(saved.getComment()).isEqualTo("bosluklu");
        assertThat(saved.getUserId()).isEqualTo(OWNER);
        assertThat(saved.getVideoId()).isEqualTo(VIDEO);
        assertThat(saved.getParentId()).isNull();
        assertThat(saved.getIsEdited()).isFalse();
    }

    @ParameterizedTest(name = "userId={0} videoId={1} metin=\"{2}\"")
    @CsvSource(nullValues = "NULL", value = {
            "NULL, 100, metin",
            "1,    NULL, metin",
            "1,    100,  ''",
            "1,    100,  '   '"
    })
    @DisplayName("eksik girdiler reddedilir ve DB'ye gidilmez")
    void rejectsInvalidInput(Long userId, Long videoId, String text) {
        assertThatThrownBy(() -> videoCommentService.addComment(userId, videoId, text))
                .isInstanceOf(RuntimeException.class);

        verifyNoInteractions(videoCommentRepository);
    }

    // --------------------------------------------------------------- addReply

    @Test
    @DisplayName("yanıtın yanıtı yazılamaz (tek seviye derinlik)")
    void cannotReplyToAReply() {
        VideoComment existingReply = Fixtures.reply(COMMENT, OWNER, VIDEO, 499L, "ben zaten yanıtım");
        when(videoCommentRepository.findById(COMMENT)).thenReturn(Optional.of(existingReply));

        assertThatThrownBy(() -> videoCommentService.addReply(INTRUDER, COMMENT, "yanıtın yanıtı"))
                .hasMessageContaining("yanıta yanıt verilemez");

        verify(videoCommentRepository, never()).save(any());
    }

    @Test
    @DisplayName("yanıt, videoId'yi üst yorumdan devralır (istemciden alınmaz)")
    void replyInheritsVideoIdFromParent() {
        VideoComment parent = Fixtures.comment(COMMENT, OWNER, VIDEO, "kök yorum");
        when(videoCommentRepository.findById(COMMENT)).thenReturn(Optional.of(parent));
        when(videoCommentRepository.save(any(VideoComment.class))).thenAnswer(i -> i.getArgument(0));

        VideoComment reply = videoCommentService.addReply(INTRUDER, COMMENT, "katiliyorum");

        assertThat(reply.getVideoId()).isEqualTo(VIDEO);
        assertThat(reply.getParentId()).isEqualTo(COMMENT);
        assertThat(reply.getUserId()).isEqualTo(INTRUDER);
        // Yanıtlar 2 yorum sınırına takılmaz, ama izleme şartı yine aranır.
        verify(videoCommentRepository, never()).countByUserIdAndVideoIdAndParentIdIsNull(anyLong(), anyLong());
        verify(watchGateService).requireInteraction(INTRUDER, VIDEO, "Yorumlara yanıt vermek");
    }

    @Test
    @DisplayName("var olmayan yoruma yanıt verilemez")
    void cannotReplyToMissingComment() {
        when(videoCommentRepository.findById(COMMENT)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> videoCommentService.addReply(OWNER, COMMENT, "yanit"))
                .hasMessageContaining("Yorum bulunamadı");
    }

    // ------------------------------------------------------------ editComment

    @Test
    @DisplayName("başkasının yorumu düzenlenemez")
    void cannotEditSomeoneElsesComment() {
        VideoComment owned = Fixtures.comment(COMMENT, OWNER, VIDEO, "benim yorumum");
        when(videoCommentRepository.findById(COMMENT)).thenReturn(Optional.of(owned));

        assertThatThrownBy(() -> videoCommentService.editComment(INTRUDER, COMMENT, "ele geçirdim"))
                .hasMessage("Bu işlem için yetkiniz yok.");

        assertThat(owned.getComment()).isEqualTo("benim yorumum");
        verify(videoCommentRepository, never()).save(any());
    }

    @Test
    @DisplayName("kendi yorumu düzenlenince düzenlendi işareti ve zaman damgası konur")
    void editingOwnCommentMarksItEdited() {
        VideoComment owned = Fixtures.comment(COMMENT, OWNER, VIDEO, "eski");
        when(videoCommentRepository.findById(COMMENT)).thenReturn(Optional.of(owned));
        when(videoCommentRepository.save(any(VideoComment.class))).thenAnswer(i -> i.getArgument(0));

        VideoComment updated = videoCommentService.editComment(OWNER, COMMENT, "  yeni  ");

        assertThat(updated.getComment()).isEqualTo("yeni");
        assertThat(updated.getIsEdited()).isTrue();
        assertThat(updated.getUpdatedAt()).isNotNull();
    }

    // -------------------------------------------------------- deleteMyComment

    @Test
    @DisplayName("başkasının yorumu silinemez")
    void cannotDeleteSomeoneElsesComment() {
        VideoComment owned = Fixtures.comment(COMMENT, OWNER, VIDEO, "benim yorumum");
        when(videoCommentRepository.findById(COMMENT)).thenReturn(Optional.of(owned));

        assertThatThrownBy(() -> videoCommentService.deleteMyComment(INTRUDER, COMMENT))
                .hasMessage("Bu işlem için yetkiniz yok.");

        verifyNoInteractions(commentRemovalService);
    }

    @Test
    @DisplayName("kendi yorumu silinebilir")
    void deletesOwnComment() {
        VideoComment owned = Fixtures.comment(COMMENT, OWNER, VIDEO, "benim yorumum");
        when(videoCommentRepository.findById(COMMENT)).thenReturn(Optional.of(owned));

        videoCommentService.deleteMyComment(OWNER, COMMENT);

        verify(commentRemovalService).remove(List.of(COMMENT));
    }

    // ------------------------------------------------------------- sayfalama

    @Test
    @DisplayName("istemci ne isterse istesin sayfa boyutu 100 ile sınırlanır")
    void clampsPageSizeToMaximum() {
        stubEmptyPage();

        videoCommentService.getRootCommentsByVideo(VIDEO, 0, 100_000);

        assertThat(capturedPageable().getPageSize()).isEqualTo(100);
    }

    @Test
    @DisplayName("negatif sayfa numarası 0'a çekilir, sıfır boyut varsayılana döner")
    void normalizesPageAndSize() {
        stubEmptyPage();

        videoCommentService.getRootCommentsByVideo(VIDEO, -5, 0);

        Pageable pageable = capturedPageable();
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(20);
    }

    @Test
    @DisplayName("yorumlar en yeniden eskiye sıralanır")
    void sortsNewestFirst() {
        stubEmptyPage();

        videoCommentService.getRootCommentsByVideo(VIDEO, 0, 20);

        Sort.Order order = capturedPageable().getSort().getOrderFor("createdAt");
        assertThat(order).isNotNull();
        assertThat(order.getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    private void stubEmptyPage() {
        when(videoCommentRepository.findByVideoIdAndParentIdIsNullOrderByCreatedAtDesc(anyLong(), any(Pageable.class)))
                .thenReturn(emptyPage());
    }

    private Pageable capturedPageable() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(videoCommentRepository)
                .findByVideoIdAndParentIdIsNullOrderByCreatedAtDesc(anyLong(), captor.capture());
        return captor.getValue();
    }

    private static Page<VideoComment> emptyPage() {
        return new PageImpl<>(List.of());
    }

    // ------------------------------------------------------------- yaptırımlar

    @Test
    @DisplayName("YASAK: yorum yasağı/timeout olan kullanıcı yorum, yanıt yazamaz ve yorum düzenleyemez")
    void sanctionedUserCannotCommentReplyOrEdit() {
        doThrow(new com.justwatch.api.exception.ForbiddenException("Susturulduğun için süresiz olarak yorum yapamazsın."))
                .when(moderationService).requireCanComment(OWNER);

        assertThatThrownBy(() -> videoCommentService.addComment(OWNER, VIDEO, "bir yorum"))
                .hasMessageContaining("yorum yapamazsın");
        assertThatThrownBy(() -> videoCommentService.addReply(OWNER, COMMENT, "bir yanıt"))
                .hasMessageContaining("yorum yapamazsın");
        assertThatThrownBy(() -> videoCommentService.editComment(OWNER, COMMENT, "yeni metin"))
                .hasMessageContaining("yorum yapamazsın");

        verify(videoCommentRepository, never()).save(any());
        verifyNoInteractions(watchGateService);
    }
}
