package com.biovote.biometric.repository;

import com.biovote.biometric.entity.BiometricCredential;
import com.biovote.biometric.entity.EnrollmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BiometricCredentialRepository extends JpaRepository<BiometricCredential, Long> {
    Optional<BiometricCredential> findByVoterId(Long voterId);

    long countByEnrollmentStatus(EnrollmentStatus status);

    @Query("""
            SELECT COUNT(bc) FROM BiometricCredential bc
            JOIN OrganizationMembership m ON m.user.id = bc.voter.user.id
            WHERE m.organization.id = :organizationId
              AND bc.enrollmentStatus = :status
            """)
    long countByOrganizationAndStatus(@Param("organizationId") Long organizationId, @Param("status") EnrollmentStatus status);
}
