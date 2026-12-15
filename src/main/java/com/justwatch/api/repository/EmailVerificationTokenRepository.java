package com.justwatch.api.repository;

import com.justwatch.api.model.EmailVerificationToken;
import com.justwatch.api.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {

    Optional<EmailVerificationToken> findByToken(String token);

    boolean existsByUserAndUsed(User user, boolean used);

    /**
     * E-postaya ait, henüz kullanılmamış en güncel doğrulama kaydı.
     * Kod eşleşmesi bilerek sorguya konmaz: yanlış kodda da kaydı bulup
     * deneme sayacını artırabilmemiz gerekiyor.
     */
    Optional<EmailVerificationToken> findTopByUser_EmailAndUsedFalseOrderByIdDesc(String email);

    /** Son üretilen kayıt (kullanılmış olsa bile) — resend bekleme süresi için. */
    Optional<EmailVerificationToken> findTopByUser_EmailOrderByIdDesc(String email);

    @Modifying
    @Query("DELETE FROM EmailVerificationToken t WHERE t.user = :user")
    void deleteAllByUser(@Param("user") User user);
}
