package com.biovote.results;

import com.biovote.candidate.entity.Candidate;
import com.biovote.candidate.entity.CandidateStatus;
import com.biovote.candidate.repository.CandidateRepository;
import com.biovote.election.entity.Election;
import com.biovote.election.entity.ElectionCategory;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.eligibility.entity.EligibilityStatus;
import com.biovote.eligibility.entity.EntitlementStatus;
import com.biovote.eligibility.repository.ElectionEligibilityRepository;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.identity.entity.User;
import com.biovote.organization.entity.Organization;
import com.biovote.organization.entity.OrganizationStatus;
import com.biovote.organization.entity.OrganizationType;
import com.biovote.results.dto.ElectionResultsResponse;
import com.biovote.results.service.ResultsService;
import com.biovote.voting.entity.BallotStatus;
import com.biovote.voting.repository.BallotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResultsServiceUnitTest {

    @Mock
    private ElectionRepository electionRepository;
    @Mock
    private CandidateRepository candidateRepository;
    @Mock
    private ElectionEligibilityRepository eligibilityRepository;
    @Mock
    private BallotRepository ballotRepository;
    @Mock
    private com.biovote.voter.repository.VoterProfileRepository voterProfileRepository;

    private ResultsService resultsService;
    private Election election;
    private Candidate c1;
    private Candidate c2;

    @BeforeEach
    void setUp() {
        resultsService = new ResultsService(electionRepository, candidateRepository, eligibilityRepository, ballotRepository, voterProfileRepository);
        Organization org = new Organization("BCET", OrganizationType.COLLEGE, "", "", "bcet@edu", OrganizationStatus.ACTIVE);
        User admin = new User("Admin", "a@b.c", "hash", null, Role.ELECTION_ADMIN, AccountStatus.ACTIVE);
        election = new Election(org, "CR Election", "", ElectionCategory.CLASS_REPRESENTATIVE,
                Instant.now().minusSeconds(3600), Instant.now().plusSeconds(3600), ElectionStatus.RESULTS_PUBLISHED, admin);
        election.setResultVisibility(com.biovote.election.entity.ResultVisibility.PUBLIC);
        ReflectionTestUtils.setField(election, "id", 1L);

        c1 = new Candidate(election, "Alice", "ID1", "CSE", "", null, CandidateStatus.ACTIVE);
        ReflectionTestUtils.setField(c1, "id", 11L);
        c2 = new Candidate(election, "Bob", "ID2", "CSE", "", null, CandidateStatus.ACTIVE);
        ReflectionTestUtils.setField(c2, "id", 12L);
    }

    @Test
    void handlesZeroVotesWithoutDivisionError() {
        when(electionRepository.findByIdWithOrganization(1L)).thenReturn(Optional.of(election));
        when(eligibilityRepository.countByElectionIdAndEligibilityStatus(1L, EligibilityStatus.ELIGIBLE)).thenReturn(10L);
        when(ballotRepository.countByElectionIdAndBallotStatus(1L, BallotStatus.VALID)).thenReturn(0L);
        when(eligibilityRepository.countByElectionIdAndEligibilityStatusAndEntitlementStatus(
                1L, EligibilityStatus.ELIGIBLE, EntitlementStatus.CONSUMED)).thenReturn(0L);
        when(candidateRepository.findByElectionIdOrderByIdAsc(1L)).thenReturn(List.of(c1, c2));
        when(ballotRepository.countValidVotesByCandidate(1L)).thenReturn(List.of());

        ElectionResultsResponse res = resultsService.getResults(1L, null);
        assertThat(res.totalValidBallots()).isZero();
        assertThat(res.participationPercentage()).isZero();
        assertThat(res.winnerNames()).isEmpty();
        assertThat(res.tie()).isFalse();
        assertThat(res.candidateResults()).allSatisfy(cr -> assertThat(cr.votePercentage()).isZero());
    }

    @Test
    void detectsTieCorrectly() {
        when(electionRepository.findByIdWithOrganization(1L)).thenReturn(Optional.of(election));
        when(eligibilityRepository.countByElectionIdAndEligibilityStatus(1L, EligibilityStatus.ELIGIBLE)).thenReturn(4L);
        when(ballotRepository.countByElectionIdAndBallotStatus(1L, BallotStatus.VALID)).thenReturn(4L);
        when(candidateRepository.findByElectionIdOrderByIdAsc(1L)).thenReturn(List.of(c1, c2));
        when(ballotRepository.countValidVotesByCandidate(1L)).thenReturn(List.of(
                new Object[]{11L, 2L},
                new Object[]{12L, 2L}
        ));

        ElectionResultsResponse res = resultsService.getResults(1L, null);
        assertThat(res.participationPercentage()).isEqualTo(100.0);
        assertThat(res.tie()).isTrue();
        assertThat(res.winnerNames()).containsExactlyInAnyOrder("Alice", "Bob");
    }
}
