package com.biovote.results.service;

import com.biovote.candidate.entity.Candidate;
import com.biovote.candidate.repository.CandidateRepository;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.common.util.CsvExportUtil;
import com.biovote.election.entity.Election;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.entity.ResultVisibility;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.eligibility.entity.EligibilityStatus;
import com.biovote.eligibility.entity.EntitlementStatus;
import com.biovote.eligibility.repository.ElectionEligibilityRepository;
import com.biovote.identity.entity.Role;
import com.biovote.results.dto.CandidateResultResponse;
import com.biovote.results.dto.ElectionResultsResponse;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.repository.VoterProfileRepository;
import com.biovote.voting.entity.BallotStatus;
import com.biovote.voting.repository.BallotRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ResultsService {

    private final ElectionRepository electionRepository;
    private final CandidateRepository candidateRepository;
    private final ElectionEligibilityRepository eligibilityRepository;
    private final BallotRepository ballotRepository;
    private final VoterProfileRepository voterProfileRepository;

    public ResultsService(ElectionRepository electionRepository,
                          CandidateRepository candidateRepository,
                          ElectionEligibilityRepository eligibilityRepository,
                          BallotRepository ballotRepository,
                          VoterProfileRepository voterProfileRepository) {
        this.electionRepository = electionRepository;
        this.candidateRepository = candidateRepository;
        this.eligibilityRepository = eligibilityRepository;
        this.ballotRepository = ballotRepository;
        this.voterProfileRepository = voterProfileRepository;
    }

    @Transactional(readOnly = true)
    public ElectionResultsResponse getResults(Long electionId, BioVoteUserPrincipal actor) {
        Election election = electionRepository.findByIdWithOrganization(electionId)
                .orElseThrow(() -> new UnauthorizedOperationException("Results are not available or access is denied"));

        enforceResultAccessPolicy(election, actor);
        return computeResults(election);
    }

    private void enforceResultAccessPolicy(Election election, BioVoteUserPrincipal actor) {
        boolean isPublished = election.getStatus() == ElectionStatus.RESULTS_PUBLISHED;
        boolean isClosedOrPublished = isPublished || election.getStatus() == ElectionStatus.CLOSED;
        boolean isPubliclyVisible = election.getResultVisibility() == ResultVisibility.PUBLIC;

        // 1. Anonymous / unauthenticated visitor
        if (actor == null) {
            if (!isPublished || !isPubliclyVisible) {
                throw new UnauthorizedOperationException("Results are not publicly available");
            }
            return;
        }

        // 2. Super Admin platform oversight (aggregate tallies once closed/published)
        if (actor.getRole() == Role.SUPER_ADMIN) {
            if (!isClosedOrPublished) {
                throw new BusinessRuleException(
                        "Results are not available until the election is closed",
                        HttpStatus.FORBIDDEN,
                        "RESULTS_NOT_PUBLISHED"
                );
            }
            return;
        }

        // 3. Cross-organization isolation check
        Long actorOrgId = actor.getOrganizationId();
        boolean sameOrganization = actorOrgId != null && actorOrgId.equals(election.getOrganization().getId());
        if (!sameOrganization) {
            if (!isPublished || !isPubliclyVisible) {
                throw new UnauthorizedOperationException("You do not have permission to access another organization's election results");
            }
            return;
        }

        // 4. Same organization — role & ResultVisibility policy enforcement
        if (actor.getRole() == Role.ELECTION_ADMIN) {
            if (!isClosedOrPublished) {
                throw new BusinessRuleException(
                        "Results are not available until the election is closed",
                        HttpStatus.FORBIDDEN,
                        "RESULTS_NOT_PUBLISHED"
                );
            }
            return;
        }

        if (!isPublished) {
            throw new BusinessRuleException(
                    "Results are not available until an administrator publishes them after election closure",
                    HttpStatus.FORBIDDEN,
                    "RESULTS_NOT_PUBLISHED"
            );
        }

        if (actor.getRole() == Role.POLLING_OFFICER) {
            if (election.getResultVisibility() == ResultVisibility.PRIVATE) {
                throw new UnauthorizedOperationException("Private election results are restricted to authorized administrators and eligible voters");
            }
            return;
        }

        if (actor.getRole() == Role.VOTER) {
            if (election.getResultVisibility() == ResultVisibility.PUBLIC
                    || election.getResultVisibility() == ResultVisibility.ORGANIZATION_MEMBERS) {
                return;
            }
            // PRIVATE: eligible voters of this election only
            boolean eligibleVoter = voterProfileRepository.findByUserId(actor.getUserId())
                    .flatMap(vp -> eligibilityRepository.findByElectionIdAndVoterId(election.getId(), vp.getId()))
                    .map(ee -> ee.getEligibilityStatus() == EligibilityStatus.ELIGIBLE)
                    .orElse(false);
            if (!eligibleVoter) {
                throw new UnauthorizedOperationException("Private election results are restricted to eligible voters of this election");
            }
            return;
        }

        throw new UnauthorizedOperationException("Your account role does not have permission to view election results");
    }

    @Transactional(readOnly = true)
    public ElectionResultsResponse computeResults(Election election) {
        Long electionId = election.getId();
        long totalEligible = eligibilityRepository.countByElectionIdAndEligibilityStatus(
                electionId, EligibilityStatus.ELIGIBLE);
        long totalValidBallots = ballotRepository.countByElectionIdAndBallotStatus(electionId, BallotStatus.VALID);
        long totalVotesCast = totalValidBallots > 0
                ? totalValidBallots
                : eligibilityRepository.countByElectionIdAndEligibilityStatusAndEntitlementStatus(
                        electionId, EligibilityStatus.ELIGIBLE, EntitlementStatus.CONSUMED);

        double participationPct = totalEligible > 0
                ? roundTwoDecimals((totalVotesCast * 100.0) / totalEligible)
                : 0.0;

        List<Candidate> candidates = candidateRepository.findByElectionIdOrderByIdAsc(electionId);
        Map<Long, Long> voteMap = new HashMap<>();
        for (Object[] row : ballotRepository.countValidVotesByCandidate(electionId)) {
            Long candidateId = (Long) row[0];
            Long count = (Long) row[1];
            voteMap.put(candidateId, count);
        }

        long maxVotes = candidates.stream()
                .mapToLong(c -> voteMap.getOrDefault(c.getId(), 0L))
                .max()
                .orElse(0L);

        List<String> winnerNames = new ArrayList<>();
        if (totalValidBallots > 0 && maxVotes > 0) {
            for (Candidate c : candidates) {
                if (voteMap.getOrDefault(c.getId(), 0L) == maxVotes) {
                    winnerNames.add(c.getName());
                }
            }
        }
        boolean tie = winnerNames.size() > 1;

        List<CandidateResultResponse> candidateResults = candidates.stream()
                .map(c -> {
                    long votes = voteMap.getOrDefault(c.getId(), 0L);
                    double pct = totalValidBallots > 0 ? roundTwoDecimals((votes * 100.0) / totalValidBallots) : 0.0;
                    boolean isWinner = totalValidBallots > 0 && maxVotes > 0 && votes == maxVotes;
                    return new CandidateResultResponse(
                            c.getId(),
                            c.getName(),
                            c.getMemberIdentifier(),
                            c.getDepartment(),
                            votes,
                            pct,
                            isWinner
                    );
                })
                .sorted(Comparator.comparingLong(CandidateResultResponse::voteCount).reversed()
                        .thenComparing(CandidateResultResponse::candidateName))
                .toList();

        return new ElectionResultsResponse(
                election.getId(),
                election.getTitle(),
                election.getOrganization().getName(),
                election.getCategory(),
                election.getStatus(),
                election.getClosedAt(),
                election.getResultsPublishedAt(),
                totalEligible,
                totalVotesCast,
                totalValidBallots,
                participationPct,
                tie,
                winnerNames,
                candidateResults
        );
    }

    @Transactional(readOnly = true)
    public String exportResultsCsv(Long electionId, BioVoteUserPrincipal actor) {
        ElectionResultsResponse results = getResults(electionId, actor);
        StringBuilder csv = new StringBuilder();
        csv.append("Election,Organization,Total Eligible,Total Valid Ballots,Participation %,Candidate,Member ID,Department,Votes,Vote %,Winner/Tied\n");
        for (CandidateResultResponse cr : results.candidateResults()) {
            csv.append(CsvExportUtil.escapeCsv(results.electionTitle())).append(',')
                    .append(CsvExportUtil.escapeCsv(results.organizationName())).append(',')
                    .append(results.totalEligibleVoters()).append(',')
                    .append(results.totalValidBallots()).append(',')
                    .append(results.participationPercentage()).append(',')
                    .append(CsvExportUtil.escapeCsv(cr.candidateName())).append(',')
                    .append(CsvExportUtil.escapeCsv(cr.memberIdentifier() != null ? cr.memberIdentifier() : "")).append(',')
                    .append(CsvExportUtil.escapeCsv(cr.department() != null ? cr.department() : "")).append(',')
                    .append(cr.voteCount()).append(',')
                    .append(cr.votePercentage()).append(',')
                    .append(cr.leadingOrWinner() ? (results.tie() ? "TIED" : "WINNER") : "")
                    .append('\n');
        }
        return csv.toString();
    }

    private double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
