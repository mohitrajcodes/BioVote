package com.biovote.organization.repository;

import com.biovote.organization.entity.Organization;
import com.biovote.organization.entity.OrganizationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {
    boolean existsByNameIgnoreCase(String name);

    Optional<Organization> findByNameIgnoreCase(String name);

    List<Organization> findByStatusOrderByNameAsc(OrganizationStatus status);

    long countByStatus(OrganizationStatus status);

    @Query("""
            SELECT o FROM Organization o
            WHERE LOWER(o.name) = LOWER(:name)
               OR (:regId <> '' AND LOWER(COALESCE(o.registrationIdentifier, '')) = :regId)
               OR (:website <> '' AND LOWER(COALESCE(o.officialWebsite, '')) = :website)
            """)
    List<Organization> findMatchingOrganizations(
            @Param("name") String name,
            @Param("regId") String regId,
            @Param("website") String website
    );
}
