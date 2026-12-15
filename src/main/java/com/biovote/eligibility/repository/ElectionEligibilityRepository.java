package com.biovote.eligibility.repository;

import com.biovote.eligibility.entity.ElectionEligibility;
import com.biovote.eligibility.entity.EligibilityStatus;
import com.biovote.eligibility.entity.EntitlementStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ElectionEligibilityRepository extends JpaRepository<ElectionEligibility, Long> {

    boolean existsByElectionIdAndVoterId(Long electionId, Long voterId);

    @EntityGraph(attributePaths = "pollingStation")
    Optional<ElectionEligibility> findByElectionIdAndVoterId(Long electionId, Long voterId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT ee FROM ElectionEligibility ee
            LEFT JOIN FETCH ee.pollingStation ps
            WHERE ee.election.id = :electionId
              AND ee.voter.id = :voterId
            """)
    Optional<ElectionEligibility> findForUpdateByElectionIdAndVoterId(
            @Param("electionId") Long electionId,
            @Param("voterId") Long voterId
    );

    @Query("""
            SELECT ee FROM ElectionEligibility ee
            JOIN FETCH ee.voter vp
            JOIN FETCH vp.user u
            LEFT JOIN FETCH ee.pollingStation ps
            WHERE ee.election.id = :electionId
            ORDER BY u.fullName ASC
            """)
    List<ElectionEligibility> findAllWithVoterByElectionId(@Param("electionId") Long electionId);

    @Query("""
            SELECT ee FROM ElectionEligibility ee
            JOIN FETCH ee.voter vp
            JOIN FETCH vp.user u
            JOIN FETCH ee.pollingStation ps
            WHERE ps.id = :stationId
              AND ee.eligibilityStatus = 'ELIGIBLE'
            ORDER BY u.fullName ASC
            """)
    List<ElectionEligibility> findEligibleVotersForStation(@Param("stationId") Long stationId);

    @Query("""
            SELECT ee FROM ElectionEligibility ee
            JOIN FETCH ee.election e
            JOIN FETCH e.organization o
            LEFT JOIN FETCH ee.pollingStation ps
            WHERE ee.voter.id = :voterId
              AND ee.eligibilityStatus = 'ELIGIBLE'
            ORDER BY e.startTime DESC
            """)
    List<ElectionEligibility> findEligibleElectionsForVoter(@Param("voterId") Long voterId);

    long countByElectionIdAndEligibilityStatus(Long electionId, EligibilityStatus status);

    long countByElectionIdAndEligibilityStatusAndEntitlementStatus(
            Long electionId, EligibilityStatus eligibilityStatus, EntitlementStatus entitlementStatus);

    long countByPollingStationIdAndEligibilityStatus(Long pollingStationId, EligibilityStatus status);

    long countByPollingStationIdAndEligibilityStatusAndEntitlementStatus(
            Long pollingStationId, EligibilityStatus eligibilityStatus, EntitlementStatus entitlementStatus);

    boolean existsByPollingStationId(Long pollingStationId);
}
