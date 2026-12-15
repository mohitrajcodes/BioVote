package com.biovote.candidate.repository;

import com.biovote.candidate.entity.Candidate;
import com.biovote.candidate.entity.CandidateStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CandidateRepository extends JpaRepository<Candidate, Long> {

    List<Candidate> findByElectionIdAndStatusOrderByIdAsc(Long electionId, CandidateStatus status);

    List<Candidate> findByElectionIdOrderByIdAsc(Long electionId);

    boolean existsByElectionIdAndNameIgnoreCase(Long electionId, String name);

    boolean existsByElectionIdAndMemberIdentifierIgnoreCase(Long electionId, String memberIdentifier);

    long countByElectionIdAndStatus(Long electionId, CandidateStatus status);

    Optional<Candidate> findByIdAndElectionId(Long candidateId, Long electionId);
}
