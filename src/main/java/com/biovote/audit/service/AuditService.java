package com.biovote.audit.service;

import com.biovote.audit.dto.AuditLogResponse;
import com.biovote.audit.entity.AuditLog;
import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.repository.AuditLogRepository;
import com.biovote.common.response.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final Clock clock;

    public AuditService(AuditLogRepository auditLogRepository, Clock clock) {
        this.auditLogRepository = auditLogRepository;
        this.clock = clock;
    }

    @Transactional
    public void record(Long actorId, String actorEmail, String action, String entityType,
                       String entityReference, AuditOutcome outcome, String metadata) {
        record(actorId, null, actorEmail, action, entityType, entityReference, outcome, metadata);
    }

    @Transactional
    public void record(Long actorId, Long organizationId, String actorEmail, String action, String entityType,
                       String entityReference, AuditOutcome outcome, String metadata) {
        AuditLog entry = new AuditLog(
                actorId,
                organizationId,
                actorEmail,
                action,
                entityType,
                entityReference,
                outcome,
                clock.instant(),
                metadata
        );
        auditLogRepository.save(entry);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDetached(Long actorId, String actorEmail, String action, String entityType,
                               String entityReference, AuditOutcome outcome, String metadata) {
        recordDetached(actorId, null, actorEmail, action, entityType, entityReference, outcome, metadata);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDetached(Long actorId, Long organizationId, String actorEmail, String action, String entityType,
                               String entityReference, AuditOutcome outcome, String metadata) {
        AuditLog entry = new AuditLog(
                actorId,
                organizationId,
                actorEmail,
                action,
                entityType,
                entityReference,
                outcome,
                clock.instant(),
                metadata
        );
        auditLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(Long organizationId, String action, String entityType,
                                                 AuditOutcome outcome, String search, int page, int size) {
        String normalizedAction = (action == null || action.isBlank()) ? null : action.trim();
        String normalizedEntity = (entityType == null || entityType.isBlank()) ? null : entityType.trim();
        String searchPattern = (search == null || search.isBlank()) ? "" : "%" + search.trim().toLowerCase() + "%";
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return PageResponse.from(
                auditLogRepository.searchAuditLogs(organizationId, normalizedAction, normalizedEntity, outcome, searchPattern, pageable)
                        .map(AuditLogResponse::from)
        );
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getRecentLogs(Long organizationId) {
        List<AuditLog> logs = organizationId != null
                ? auditLogRepository.findTop15ByOrganizationIdOrderByTimestampDescIdDesc(organizationId)
                : auditLogRepository.findTop15ByOrderByTimestampDescIdDesc();
        return logs.stream()
                .map(AuditLogResponse::from)
                .toList();
    }
}
