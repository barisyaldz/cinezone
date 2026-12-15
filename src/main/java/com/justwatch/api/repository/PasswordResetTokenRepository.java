package com.justwatch.api.repository;

import com.justwatch.api.model.PasswordResetToken;
import com.justwatch.api.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByToken(String token);

    /**
     * E-postaya ait, henüz kullanılmamış en güncel sıfırlama kaydı.
     * Kod eşleşmesi bilerek sorguya konmaz: yanlış kodda da kaydı bulup
     * deneme sayacını artırabilmemiz gerekiyor.
     */
    Optional<PasswordResetToken> findTopByUser_EmailAndUsedFalseOrderByIdDesc(String email);

    /** Son üretilen kayıt (kullanılmış olsa bile) — resend bekleme süresi için. */
    Optional<PasswordResetToken> findTopByUser_EmailOrderByIdDesc(String email);

    @Modifying
    @Query("DELETE FROM PasswordResetToken t WHERE t.user = :user")
    void deleteAllByUser(@Param("user") User user);
}
