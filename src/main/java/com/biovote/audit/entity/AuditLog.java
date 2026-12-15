package com.biovote.audit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "organization_id")
    private Long organizationId;

    @Column(name = "actor_email", length = 160)
    private String actorEmail;

    @Column(name = "action", nullable = false, length = 80)
    private String action;

    @Column(name = "entity_type", nullable = false, length = 60)
    private String entityType;

    @Column(name = "entity_reference", length = 120)
    private String entityReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 30)
    private AuditOutcome outcome;

    @Column(name = "timestamp", nullable = false)
    private Instant timestamp = Instant.now();

    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    protected AuditLog() {
    }

    public AuditLog(Long actorId, Long organizationId, String actorEmail, String action, String entityType,
                    String entityReference, AuditOutcome outcome, Instant timestamp, String metadata) {
        this.actorId = actorId;
        this.organizationId = organizationId;
        this.actorEmail = actorEmail;
        this.action = action;
        this.entityType = entityType;
        this.entityReference = entityReference;
        this.outcome = outcome;
        this.timestamp = timestamp != null ? timestamp : Instant.now();
        this.metadata = metadata;
    }

    public AuditLog(Long actorId, String actorEmail, String action, String entityType,
                    String entityReference, AuditOutcome outcome, Instant timestamp, String metadata) {
        this(actorId, null, actorEmail, action, entityType, entityReference, outcome, timestamp, metadata);
    }

    public Long getId() {
        return id;
    }

    public Long getActorId() {
        return actorId;
    }

    public Long getOrganizationId() {
        return organizationId;
    }

    public String getActorEmail() {
        return actorEmail;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public String getEntityReference() {
        return entityReference;
    }

    public AuditOutcome getOutcome() {
        return outcome;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getMetadata() {
        return metadata;
    }
}
