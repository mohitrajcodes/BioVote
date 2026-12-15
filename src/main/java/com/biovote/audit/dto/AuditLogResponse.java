package com.biovote.audit.dto;

import com.biovote.audit.entity.AuditLog;
import com.biovote.audit.entity.AuditOutcome;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        Long actorId,
        String actorEmail,
        String action,
        String entityType,
        String entityReference,
        AuditOutcome outcome,
        Instant timestamp,
        String metadata
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getActorId(),
                log.getActorEmail(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityReference(),
                log.getOutcome(),
                log.getTimestamp(),
                log.getMetadata()
        );
    }
}
