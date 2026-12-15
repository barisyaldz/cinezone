package com.justwatch.api.repository;

import com.justwatch.api.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByDisplayName(String displayName);

    boolean existsByRole(String role);

    long countByEnabled(Boolean enabled);

    long countByRole(String role);

    @Query("select u from User u where lower(u.email) like lower(concat('%', :query, '%')) or lower(u.displayName) like lower(concat('%', :query, '%'))")
    Page<User> searchByEmailOrDisplayName(@Param("query") String query, Pageable pageable);

    java.util.List<User> findAllByRole(String role);

    /**
     * Bildirim gönderilecek yöneticiler. Sadece id çekilir: User entity'sinin
     * tamamı (şifre hash'i dahil) belleğe alınmaz.
     */
    @Query("select u.id from User u where u.role in :roles")
    java.util.List<Long> findIdsByRoleIn(@Param("roles") java.util.Collection<String> roles);

    @Query("select u.id from User u where u.enabled = true")
    java.util.List<Long> findEnabledIds();

    @Query("select u.id from User u")
    java.util.List<Long> findAllIds();

    /** Kullanıcının verilmiş tüm token'larını geçersiz kılar (bkz. User.tokenVersion). */
    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Modifying
    @Query("update User u set u.tokenVersion = coalesce(u.tokenVersion, 0) + 1 where u.id = :id")
    int bumpTokenVersion(@Param("id") Long id);

    @Query("select coalesce(u.tokenVersion, 0) from User u where u.id = :id")
    Integer findTokenVersion(@Param("id") Long id);
}
