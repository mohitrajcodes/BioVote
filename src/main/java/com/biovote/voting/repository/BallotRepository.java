package com.biovote.voting.repository;

import com.biovote.voting.entity.Ballot;
import com.biovote.voting.entity.BallotStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BallotRepository extends JpaRepository<Ballot, Long> {

    boolean existsByReceiptId(String receiptId);

    @Query("""
            SELECT b FROM Ballot b
            JOIN FETCH b.election e
            WHERE b.receiptId = :receiptId
            """)
    Optional<Ballot> findByReceiptIdWithElection(@Param("receiptId") String receiptId);

    long countByElectionIdAndBallotStatus(Long electionId, BallotStatus status);

    @Query("""
            SELECT b.candidate.id, COUNT(b)
            FROM Ballot b
            WHERE b.election.id = :electionId
              AND b.ballotStatus = 'VALID'
            GROUP BY b.candidate.id
            """)
    List<Object[]> countValidVotesByCandidate(@Param("electionId") Long electionId);
}
