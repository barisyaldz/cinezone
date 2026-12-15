package com.justwatch.api.repository;

import com.justwatch.api.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {

    /** Süzgeç listesi için işlem yapmış yöneticiler; satır: [actorId, en son kayıttaki id]. */
    @Query("select a.actorId, max(a.id) from AuditLog a where a.actorId is not null group by a.actorId")
    List<Object[]> findLastEntryPerActor();
}
