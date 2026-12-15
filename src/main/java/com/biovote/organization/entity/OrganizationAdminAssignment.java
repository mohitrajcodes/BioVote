package com.biovote.organization.entity;

import com.biovote.identity.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "organization_admin_assignments")
public class OrganizationAdminAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by")
    private User assignedBy;

    @Column(name = "is_primary", nullable = false)
    private boolean primary = true;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    protected OrganizationAdminAssignment() {
    }

    public OrganizationAdminAssignment(Organization organization, User user, User assignedBy, boolean primary) {
        this.organization = organization;
        this.user = user;
        this.assignedBy = assignedBy;
        this.primary = primary;
    }

    @PrePersist
    void onCreate() {
        this.assignedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Organization getOrganization() { return organization; }
    public User getUser() { return user; }
    public User getAssignedBy() { return assignedBy; }
    public boolean isPrimary() { return primary; }
    public Instant getAssignedAt() { return assignedAt; }
}
