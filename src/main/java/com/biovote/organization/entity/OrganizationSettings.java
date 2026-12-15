package com.biovote.organization.entity;

import com.biovote.election.entity.ResultVisibility;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "organization_settings")
public class OrganizationSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false, unique = true)
    private Organization organization;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_result_visibility", nullable = false, length = 30)
    private ResultVisibility defaultResultVisibility = ResultVisibility.PRIVATE;

    @Column(name = "allow_public_results", nullable = false)
    private boolean allowPublicResults = false;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected OrganizationSettings() {
    }

    public OrganizationSettings(Organization organization, ResultVisibility defaultResultVisibility,
                                boolean allowPublicResults, Long updatedBy) {
        this.organization = organization;
        this.defaultResultVisibility = defaultResultVisibility;
        this.allowPublicResults = allowPublicResults;
        this.updatedBy = updatedBy;
    }

    @PrePersist
    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Organization getOrganization() { return organization; }
    public ResultVisibility getDefaultResultVisibility() { return defaultResultVisibility; }
    public void setDefaultResultVisibility(ResultVisibility defaultResultVisibility) { this.defaultResultVisibility = defaultResultVisibility; }
    public boolean isAllowPublicResults() { return allowPublicResults; }
    public void setAllowPublicResults(boolean allowPublicResults) { this.allowPublicResults = allowPublicResults; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
}
