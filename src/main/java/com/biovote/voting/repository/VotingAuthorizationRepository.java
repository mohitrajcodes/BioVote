package com.biovote.voting.repository;

import com.biovote.voting.entity.VotingAuthorization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface VotingAuthorizationRepository extends JpaRepository<VotingAuthorization, Long> {

    Optional<VotingAuthorization> findByTokenHash(String tokenHash);

    @Query("""
            SELECT COUNT(v) > 0 FROM VotingAuthorization v
            WHERE v.pollingStation.id = :stationId
              AND v.status = 'ISSUED'
              AND v.expiresAt > :now
            """)
    boolean existsActiveForStation(@Param("stationId") Long stationId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE VotingAuthorization v
            SET v.status = 'EXPIRED'
            WHERE v.pollingStation.id = :stationId
              AND v.status = 'ISSUED'
              AND v.expiresAt <= :now
            """)
    int expireStaleForStation(@Param("stationId") Long stationId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE VotingAuthorization v
            SET v.status = 'REVOKED'
            WHERE v.id = :id
              AND v.status = 'ISSUED'
            """)
    int revokeUnused(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE VotingAuthorization v
            SET v.status = 'CONSUMED', v.consumedAt = :now
            WHERE v.id = :id
              AND v.status = 'ISSUED'
              AND v.expiresAt > :now
            """)
    int consumeAtomically(@Param("id") Long id, @Param("now") Instant now);
}
