package com.justwatch.api.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.justwatch.api.model.User;
import com.justwatch.api.repository.VideoCommentRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Hesabı ve kişisel kayıtlarını siler. Kullanıcının kendi hesabını silmesi ve adminin kullanıcı
 * silmesi aynı yolu kullanır. Tablolar arasında yabancı anahtar olmadığı için her şey burada
 * açıkça silinir: users.id'ye bağlı YENİ BİR TABLO EKLENİNCE BURAYA DA EKLENMELİ.
 *
 * Yaptırımlar ve kullanıcı hakkındaki şikâyetler denetim kaydı olarak kalır; IP banı da bu
 * kayda bağlı olduğu için hesap silinerek aşılamaz.
 */
@Service
public class AccountDeletionService {

    /** Tek sahibi userId olan kayıtlar. */
    private static final List<String> OWNED = List.of(
            "CommentLike", "VideoLike", "VideoRating", "VideoProgress", "VideoWatchTime", "WatchHistory",
            "WatchlistItem", "MustWatch", "Notification", "UserTag", "QuestBaseline", "LoginHistory",
            "PasswordHistory", "LoginChallenge", "UserStaffRole", "StaffSupportCategory");

    private static final Logger log = LoggerFactory.getLogger(AccountDeletionService.class);

    private final EntityManager em;
    private final VideoCommentRepository videoCommentRepository;
    private final CommentRemovalService commentRemovalService;

    public AccountDeletionService(EntityManager em, VideoCommentRepository videoCommentRepository,
                                  CommentRemovalService commentRemovalService) {
        this.em = em;
        this.videoCommentRepository = videoCommentRepository;
        this.commentRemovalService = commentRemovalService;
    }

    @Transactional
    public void delete(User user) {
        Long id = user.getId();
        commentRemovalService.remove(videoCommentRepository.findIdsByUserId(id));
        OWNED.forEach(entity -> run("DELETE FROM " + entity + " e WHERE e.userId = :id", id));
        run("DELETE FROM EmailVerificationToken t WHERE t.user.id = :id", id);
        run("DELETE FROM PasswordResetToken t WHERE t.user.id = :id", id);
        run("DELETE FROM Message m WHERE m.senderId = :id OR m.receiverId = :id", id);
        run("DELETE FROM UserBlock b WHERE b.blockerId = :id OR b.blockedId = :id", id);
        run("DELETE FROM SupportTicketMessage m WHERE m.ticketId IN (SELECT t.id FROM SupportTicket t WHERE t.userId = :id)", id);
        run("DELETE FROM SupportTicket t WHERE t.userId = :id", id);
        run("UPDATE SupportTicket t SET t.assignedStaffId = NULL WHERE t.assignedStaffId = :id", id);
        run("DELETE FROM Report r WHERE r.reporterId = :id", id);
        run("DELETE FROM User u WHERE u.id = :id", id);
        deleteAvatarFile(user);
    }

    private static void deleteAvatarFile(User user) {
        String url = user.getAvatarUrl();
        if (url == null) return;
        String name = url.substring(url.lastIndexOf('/') + 1);
        if (!name.matches(user.getId() + "_\\d+\\.\\w+")) return; // yalnız kendi yüklediği dosya
        try {
            Files.deleteIfExists(Paths.get(ProfileService.AVATAR_DIR).resolve(name));
        } catch (IOException e) {
            log.warn("Silinen hesabın avatarı kaldırılamadı: {}", name);
        }
    }

    private void run(String jpql, Long id) {
        em.createQuery(jpql).setParameter("id", id).executeUpdate();
    }
}
