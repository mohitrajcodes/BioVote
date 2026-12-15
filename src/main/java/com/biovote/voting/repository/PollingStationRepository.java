package com.biovote.voting.repository;

import com.biovote.election.entity.ElectionStatus;
import com.biovote.voting.entity.PollingStation;
import com.biovote.voting.entity.PollingStationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PollingStationRepository extends JpaRepository<PollingStation, Long> {

    boolean existsByElectionIdAndStationCodeIgnoreCase(Long electionId, String stationCode);

    boolean existsByElectionIdAndAssignedOfficerId(Long electionId, Long assignedOfficerId);

    boolean existsByElectionIdAndAssignedOfficerIdAndIdNot(Long electionId, Long assignedOfficerId, Long stationId);

    boolean existsByElectionIdAndAssignedOfficerIsNull(Long electionId);

    @Query("""
            SELECT ps FROM PollingStation ps
            JOIN FETCH ps.organization o
            JOIN FETCH ps.election e
            LEFT JOIN FETCH ps.assignedOfficer officer
            WHERE ps.id = :id
            """)
    Optional<PollingStation> findWithDetailsById(@Param("id") Long id);

    @Query("""
            SELECT ps FROM PollingStation ps
            JOIN FETCH ps.organization o
            JOIN FETCH ps.election e
            LEFT JOIN FETCH ps.assignedOfficer officer
            WHERE e.id = :electionId
            ORDER BY ps.stationCode ASC
            """)
    List<PollingStation> findByElectionIdWithDetails(@Param("electionId") Long electionId);

    @Query("""
            SELECT ps FROM PollingStation ps
            JOIN FETCH ps.organization o
            JOIN FETCH ps.election e
            JOIN FETCH ps.assignedOfficer officer
            WHERE officer.id = :officerId
              AND o.id = :organizationId
            ORDER BY e.status ASC, ps.stationCode ASC
            """)
    List<PollingStation> findAssignedToOfficer(
            @Param("officerId") Long officerId,
            @Param("organizationId") Long organizationId
    );

    @Query("""
            SELECT ps FROM PollingStation ps
            JOIN FETCH ps.organization o
            JOIN FETCH ps.election e
            JOIN FETCH ps.assignedOfficer officer
            WHERE officer.id = :officerId
              AND o.id = :organizationId
              AND ps.status = :stationStatus
              AND e.status = :electionStatus
            ORDER BY ps.stationCode ASC
            """)
    List<PollingStation> findActiveBoothStationsForOfficer(
            @Param("officerId") Long officerId,
            @Param("organizationId") Long organizationId,
            @Param("stationStatus") PollingStationStatus stationStatus,
            @Param("electionStatus") ElectionStatus electionStatus
    );

    @Query("""
            SELECT ps FROM PollingStation ps
            JOIN FETCH ps.election e
            WHERE ps.assignedOfficer.id = :officerId
              AND e.id <> :electionId
              AND ps.status = 'ACTIVE'
              AND e.status IN ('DRAFT', 'SCHEDULED', 'OPEN')
            """)
    List<PollingStation> findOtherActiveStationsForOfficer(
            @Param("officerId") Long officerId,
            @Param("electionId") Long electionId
    );
}
