package com.biovote.voter.repository;

import com.biovote.voter.entity.VerificationStatus;
import com.biovote.voter.entity.VoterProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VoterProfileRepository extends JpaRepository<VoterProfile, Long> {

    @Query("""
            SELECT vp FROM VoterProfile vp
            JOIN FETCH vp.user u
            WHERE u.id = :userId
            """)
    Optional<VoterProfile> findByUserId(@Param("userId") Long userId);

    @Query("""
            SELECT vp FROM VoterProfile vp
            JOIN FETCH vp.user u
            JOIN OrganizationMembership m ON m.user.id = u.id
            WHERE m.organization.id = :organizationId
              AND LOWER(m.memberIdentifier) = LOWER(:memberIdentifier)
            """)
    Optional<VoterProfile> findByOrganizationAndMemberIdentifier(
            @Param("organizationId") Long organizationId,
            @Param("memberIdentifier") String memberIdentifier
    );

    @Query(value = """
            SELECT vp FROM VoterProfile vp
            JOIN FETCH vp.user u
            JOIN OrganizationMembership m ON m.user.id = u.id
            WHERE (:organizationId IS NULL OR m.organization.id = :organizationId)
              AND (:status IS NULL OR vp.verificationStatus = :status)
              AND (:deptLower = '' OR LOWER(m.department) = :deptLower)
              AND (:searchPattern = '' OR LOWER(u.fullName) LIKE :searchPattern
                   OR LOWER(u.email) LIKE :searchPattern
                   OR LOWER(m.memberIdentifier) LIKE :searchPattern)
            """,
            countQuery = """
            SELECT COUNT(vp) FROM VoterProfile vp
            JOIN vp.user u
            JOIN OrganizationMembership m ON m.user.id = u.id
            WHERE (:organizationId IS NULL OR m.organization.id = :organizationId)
              AND (:status IS NULL OR vp.verificationStatus = :status)
              AND (:deptLower = '' OR LOWER(m.department) = :deptLower)
              AND (:searchPattern = '' OR LOWER(u.fullName) LIKE :searchPattern
                   OR LOWER(u.email) LIKE :searchPattern
                   OR LOWER(m.memberIdentifier) LIKE :searchPattern)
            """)
    Page<VoterProfile> searchVoters(
            @Param("organizationId") Long organizationId,
            @Param("status") VerificationStatus status,
            @Param("deptLower") String deptLower,
            @Param("searchPattern") String searchPattern,
            Pageable pageable
    );

    @Query("""
            SELECT vp FROM VoterProfile vp
            JOIN FETCH vp.user u
            JOIN OrganizationMembership m ON m.user.id = u.id
            WHERE m.organization.id = :organizationId
              AND vp.verificationStatus = :status
            ORDER BY u.fullName ASC
            """)
    List<VoterProfile> findAllByOrganizationAndStatus(
            @Param("organizationId") Long organizationId,
            @Param("status") VerificationStatus status
    );

    long countByVerificationStatus(VerificationStatus status);

    @Query("""
            SELECT COUNT(vp) FROM VoterProfile vp
            JOIN OrganizationMembership m ON m.user.id = vp.user.id
            WHERE m.organization.id = :organizationId
              AND vp.verificationStatus = :status
            """)
    long countByOrganizationAndStatus(@Param("organizationId") Long organizationId, @Param("status") VerificationStatus status);

    @Query("""
            SELECT COUNT(vp) FROM VoterProfile vp
            JOIN OrganizationMembership m ON m.user.id = vp.user.id
            WHERE m.organization.id = :organizationId
            """)
    long countByOrganization(@Param("organizationId") Long organizationId);
}
