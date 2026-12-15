package com.biovote.biometric.repository;

import com.biovote.biometric.entity.WebAuthnCeremonyType;
import com.biovote.biometric.entity.WebAuthnChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface WebAuthnChallengeRepository extends JpaRepository<WebAuthnChallenge, Long> {

    @Query("""
            SELECT c FROM WebAuthnChallenge c
            JOIN FETCH c.voter vp
            JOIN FETCH vp.user u
            LEFT JOIN FETCH c.election e
            LEFT JOIN FETCH c.pollingStation ps
            JOIN FETCH c.initiatedByUser actor
            WHERE c.challenge = :challenge
            """)
    Optional<WebAuthnChallenge> findWithDetailsByChallenge(@Param("challenge") String challenge);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE WebAuthnChallenge c
            SET c.status = 'CONSUMED', c.consumedAt = :now
            WHERE c.id = :id
              AND c.status = 'PENDING'
              AND c.expiresAt > :now
            """)
    int consumeAtomically(@Param("id") Long id, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE WebAuthnChallenge c
            SET c.status = 'CANCELLED'
            WHERE c.voter.id = :voterId
              AND c.ceremonyType = :ceremonyType
              AND c.status = 'PENDING'
            """)
    int cancelPendingForVoterAndCeremony(
            @Param("voterId") Long voterId,
            @Param("ceremonyType") WebAuthnCeremonyType ceremonyType
    );

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE WebAuthnChallenge c
            SET c.status = 'EXPIRED'
            WHERE c.pollingStation.id = :stationId
              AND c.ceremonyType = 'VOTING_VERIFICATION'
              AND c.status = 'PENDING'
              AND c.expiresAt <= :now
            """)
    int expireStaleForStation(@Param("stationId") Long stationId, @Param("now") Instant now);
}
