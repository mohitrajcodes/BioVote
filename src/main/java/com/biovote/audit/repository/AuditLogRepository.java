package com.biovote.audit.repository;

import com.biovote.audit.entity.AuditLog;
import com.biovote.audit.entity.AuditOutcome;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            SELECT a FROM AuditLog a
            WHERE (:organizationId IS NULL OR a.organizationId = :organizationId)
              AND (:action IS NULL OR a.action = :action)
              AND (:entityType IS NULL OR a.entityType = :entityType)
              AND (:outcome IS NULL OR a.outcome = :outcome)
              AND (:searchPattern = '' OR LOWER(a.action) LIKE :searchPattern
                   OR LOWER(COALESCE(a.actorEmail, '')) LIKE :searchPattern
                   OR LOWER(COALESCE(a.entityReference, '')) LIKE :searchPattern
                   OR LOWER(COALESCE(a.metadata, '')) LIKE :searchPattern)
            ORDER BY a.timestamp DESC, a.id DESC
            """)
    Page<AuditLog> searchAuditLogs(
            @Param("organizationId") Long organizationId,
            @Param("action") String action,
            @Param("entityType") String entityType,
            @Param("outcome") AuditOutcome outcome,
            @Param("searchPattern") String searchPattern,
            Pageable pageable
    );

    List<AuditLog> findTop15ByOrderByTimestampDescIdDesc();

    List<AuditLog> findTop15ByOrganizationIdOrderByTimestampDescIdDesc(Long organizationId);
}
