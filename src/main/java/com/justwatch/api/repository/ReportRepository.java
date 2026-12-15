package com.justwatch.api.repository;

import com.justwatch.api.model.Report;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, Long> {

    Page<Report> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);

    Page<Report> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByStatus(String status);

    boolean existsByReporterIdAndTypeAndTargetIdAndStatus(Long reporterId, String type, Long targetId, String status);

    long countByReporterId(Long reporterId);

    long countByReportedUserId(Long reportedUserId);

    /** Admin kullanıcı sayfası: yaptığı ve hakkında yapılan şikâyetler. */
    @org.springframework.data.jpa.repository.Query(
            "select r from Report r where r.reporterId = :userId or r.reportedUserId = :userId order by r.createdAt desc")
    Page<Report> findInvolving(@org.springframework.data.repository.query.Param("userId") Long userId, Pageable pageable);
}
