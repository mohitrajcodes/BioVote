package com.biovote.organization.repository;

import com.biovote.organization.entity.ApplicationStatus;
import com.biovote.organization.entity.OrganizationApplication;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrganizationApplicationRepository extends JpaRepository<OrganizationApplication, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM OrganizationApplication a WHERE a.id = :id")
    Optional<OrganizationApplication> findForUpdateById(@Param("id") Long id);

    Optional<OrganizationApplication> findByApplicationReferenceIgnoreCase(String applicationReference);

    List<OrganizationApplication> findByApplicantUserIdOrderBySubmittedAtDesc(Long applicantUserId);

    @Query("""
            SELECT a FROM OrganizationApplication a
            WHERE (:status IS NULL OR a.applicationStatus = :status)
              AND (:searchPattern = '' OR LOWER(a.organizationName) LIKE :searchPattern
                   OR LOWER(a.applicationReference) LIKE :searchPattern
                   OR LOWER(a.representativeName) LIKE :searchPattern
                   OR LOWER(a.representativeEmail) LIKE :searchPattern)
            """)
    Page<OrganizationApplication> searchApplications(
            @Param("status") ApplicationStatus status,
            @Param("searchPattern") String searchPattern,
            Pageable pageable
    );

    long countByApplicationStatus(ApplicationStatus status);

    @Query("""
            SELECT a FROM OrganizationApplication a
            WHERE a.id <> :excludeId
              AND a.applicationStatus IN ('PENDING', 'UNDER_REVIEW', 'NEEDS_MORE_INFORMATION', 'APPROVED')
              AND (LOWER(a.organizationName) = LOWER(:orgName)
                   OR (:regId <> '' AND LOWER(COALESCE(a.registrationIdentifier, '')) = :regId)
                   OR (:website <> '' AND LOWER(COALESCE(a.officialWebsite, '')) = :website))
            """)
    List<OrganizationApplication> findPotentialDuplicates(
            @Param("excludeId") Long excludeId,
            @Param("orgName") String orgName,
            @Param("regId") String regId,
            @Param("website") String website
    );

    boolean existsByApplicantUserIdAndApplicationStatusIn(Long applicantUserId, List<ApplicationStatus> statuses);
}
