package com.justwatch.api.repository;

import com.justwatch.api.model.LoginHistory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LoginHistoryRepository extends JpaRepository<LoginHistory, Long> {

    org.springframework.data.domain.Page<LoginHistory> findByUserId(Long userId, org.springframework.data.domain.Pageable pageable);

    List<LoginHistory> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    /** Bu kullanıcı daha önce bu IP den giriş yapmış mı? Yeni cihaz uyarısı için. */
    boolean existsByUserIdAndIpAddress(Long userId, String ipAddress);

    /** Kullanıcının giriş yaptığı tüm farklı IP adresleri (IP banı için). */
    @Query("SELECT DISTINCT h.ipAddress FROM LoginHistory h WHERE h.userId = :userId AND h.ipAddress IS NOT NULL")
    List<String> findDistinctIpsByUserId(@Param("userId") Long userId);
}
