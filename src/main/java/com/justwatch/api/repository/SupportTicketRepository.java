package com.justwatch.api.repository;

import com.justwatch.api.model.SupportCategory;
import com.justwatch.api.model.SupportStatus;
import com.justwatch.api.model.SupportTicket;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

    boolean existsByUserIdAndCategoryAndStatusNot(Long userId, SupportCategory category, SupportStatus status);


    List<SupportTicket> findByUserIdOrderByLastMessageAtDesc(Long userId);

    long countByUserIdAndUserUnreadTrue(Long userId);

    /**
     * Ekip üyesinin görebileceği talepler: kategorisi listede olan ve kendisine ait
     * olmayanlar. Yanıt bekleyenler önce gelir. status/category null ise filtre yok.
     */
    @Query("SELECT t FROM SupportTicket t WHERE t.category IN :categories AND t.userId <> :staffId " +
           "AND (:status IS NULL OR t.status = :status) AND (:category IS NULL OR t.category = :category) " +
           "ORDER BY CASE WHEN t.status = com.justwatch.api.model.SupportStatus.OPEN THEN 0 ELSE 1 END, t.lastMessageAt DESC")
    Page<SupportTicket> findForStaff(@Param("categories") Collection<SupportCategory> categories,
                                     @Param("staffId") Long staffId,
                                     @Param("status") SupportStatus status,
                                     @Param("category") SupportCategory category,
                                     Pageable pageable);

    @Query("SELECT COUNT(t) FROM SupportTicket t WHERE t.category IN :categories AND t.userId <> :staffId " +
           "AND t.status = com.justwatch.api.model.SupportStatus.OPEN")
    long countOpenForStaff(@Param("categories") Collection<SupportCategory> categories,
                           @Param("staffId") Long staffId);
}
