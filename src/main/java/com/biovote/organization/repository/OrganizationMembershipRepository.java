package com.biovote.organization.repository;

import com.biovote.organization.entity.OrganizationMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrganizationMembershipRepository extends JpaRepository<OrganizationMembership, Long> {

    boolean existsByOrganizationIdAndMemberIdentifierIgnoreCase(Long organizationId, String memberIdentifier);

    Optional<OrganizationMembership> findFirstByUserIdOrderByIdAsc(Long userId);

    @Query("""
            SELECT m FROM OrganizationMembership m
            JOIN FETCH m.user u
            JOIN FETCH m.organization o
            WHERE u.id = :userId
            ORDER BY m.id ASC
            """)
    Optional<OrganizationMembership> findPrimaryWithDetailsByUserId(@Param("userId") Long userId);

    @Query("""
            SELECT m FROM OrganizationMembership m
            JOIN FETCH m.user u
            JOIN FETCH m.organization o
            WHERE o.id = :organizationId
              AND LOWER(m.memberIdentifier) = LOWER(:memberIdentifier)
            """)
    Optional<OrganizationMembership> findWithDetailsByOrgAndMemberIdentifier(
            @Param("organizationId") Long organizationId,
            @Param("memberIdentifier") String memberIdentifier
    );

    @Query("""
            SELECT DISTINCT m.department FROM OrganizationMembership m
            WHERE m.organization.id = :organizationId
            ORDER BY m.department ASC
            """)
    List<String> findDistinctDepartmentsByOrganizationId(@Param("organizationId") Long organizationId);

    @Query("""
            SELECT m FROM OrganizationMembership m
            JOIN FETCH m.user u
            WHERE m.organization.id = :organizationId
              AND u.role IN ('ELECTION_ADMIN', 'POLLING_OFFICER')
            ORDER BY u.role ASC, u.fullName ASC
            """)
    List<OrganizationMembership> findStaffByOrganizationId(@Param("organizationId") Long organizationId);

    @Query("""
            SELECT m FROM OrganizationMembership m
            JOIN FETCH m.user u
            WHERE m.organization.id = :organizationId
              AND u.role = 'POLLING_OFFICER'
              AND u.accountStatus = 'ACTIVE'
              AND m.membershipStatus = 'ACTIVE'
            ORDER BY u.fullName ASC
            """)
    List<OrganizationMembership> findActivePollingOfficersByOrganizationId(@Param("organizationId") Long organizationId);
}
