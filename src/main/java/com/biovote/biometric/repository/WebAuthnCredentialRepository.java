package com.biovote.biometric.repository;

import com.biovote.biometric.entity.WebAuthnCredential;
import com.biovote.biometric.entity.WebAuthnCredentialStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WebAuthnCredentialRepository extends JpaRepository<WebAuthnCredential, Long> {

    boolean existsByCredentialId(String credentialId);

    @Query("""
            SELECT wc FROM WebAuthnCredential wc
            JOIN FETCH wc.voter vp
            JOIN FETCH vp.user u
            WHERE wc.credentialId = :credentialId
            """)
    Optional<WebAuthnCredential> findWithVoterByCredentialId(@Param("credentialId") String credentialId);

    List<WebAuthnCredential> findByVoterIdOrderByCreatedAtDesc(Long voterId);

    List<WebAuthnCredential> findByVoterIdAndStatusOrderByCreatedAtDesc(Long voterId, WebAuthnCredentialStatus status);

    long countByVoterIdAndStatus(Long voterId, WebAuthnCredentialStatus status);
}
