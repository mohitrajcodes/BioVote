package com.biovote.election.controller;

import com.biovote.candidate.dto.CandidateCreateRequest;
import com.biovote.candidate.dto.CandidateResponse;
import com.biovote.candidate.service.CandidateService;
import com.biovote.common.response.ApiResponse;
import com.biovote.election.dto.ElectionCreateRequest;
import com.biovote.election.dto.ElectionResponse;
import com.biovote.election.dto.ElectionUpdateRequest;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.service.ElectionService;
import com.biovote.eligibility.dto.EligibilityAssignRequest;
import com.biovote.eligibility.dto.EligibilityRecordResponse;
import com.biovote.eligibility.dto.StationVoterAssignRequest;
import com.biovote.eligibility.service.EligibilityService;
import com.biovote.identity.entity.Role;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voting.dto.PollingStationCreateRequest;
import com.biovote.voting.dto.PollingStationResponse;
import com.biovote.voting.dto.StationOfficerAssignRequest;
import com.biovote.voting.entity.PollingStationStatus;
import com.biovote.voting.service.PollingStationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/elections")
public class ElectionController {

    private final ElectionService electionService;
    private final CandidateService candidateService;
    private final EligibilityService eligibilityService;
    private final PollingStationService pollingStationService;

    public ElectionController(ElectionService electionService,
                              CandidateService candidateService,
                              EligibilityService eligibilityService,
                              PollingStationService pollingStationService) {
        this.electionService = electionService;
        this.candidateService = candidateService;
        this.eligibilityService = eligibilityService;
        this.pollingStationService = pollingStationService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ResponseEntity<ApiResponse<ElectionResponse>> create(
            @Valid @RequestBody ElectionCreateRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        ElectionResponse created = electionService.createElection(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Election created in DRAFT state", created));
    }

    @GetMapping
    public ApiResponse<List<ElectionResponse>> list(
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) ElectionStatus status,
            @RequestParam(required = false) String search,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        if (actor == null || (actor.getRole() != Role.SUPER_ADMIN && actor.getOrganizationId() == null)) {
            return ApiResponse.ok(List.of());
        }
        Long scopedOrgId = actor.getRole() != Role.SUPER_ADMIN ? actor.getOrganizationId() : organizationId;
        return ApiResponse.ok(electionService.listElections(scopedOrgId, status, search));
    }

    @GetMapping("/{id}")
    public ApiResponse<ElectionResponse> getById(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(electionService.getElectionDetailForActor(id, actor));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<ElectionResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody ElectionUpdateRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Election updated", electionService.updateElection(id, request, actor));
    }

    @PostMapping("/{id}/schedule")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<ElectionResponse> schedule(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Election scheduled", electionService.scheduleElection(id, actor));
    }

    @PostMapping("/{id}/open")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<ElectionResponse> open(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Election is now OPEN for voting", electionService.openElection(id, actor));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<ElectionResponse> close(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Election is now CLOSED", electionService.closeElection(id, actor));
    }

    @PostMapping("/{id}/publish-results")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<ElectionResponse> publishResults(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Election results published", electionService.publishResults(id, actor));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<ElectionResponse> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Election cancelled", electionService.cancelElection(id, actor));
    }

    @PostMapping("/{id}/candidates")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ResponseEntity<ApiResponse<CandidateResponse>> addCandidate(
            @PathVariable Long id,
            @Valid @RequestBody CandidateCreateRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        CandidateResponse created = candidateService.addCandidate(id, request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Candidate registered", created));
    }

    @PatchMapping("/{id}/candidates/{candidateId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<CandidateResponse> updateCandidate(
            @PathVariable Long id,
            @PathVariable Long candidateId,
            @Valid @RequestBody CandidateCreateRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Candidate updated", candidateService.updateCandidate(id, candidateId, request, actor));
    }

    @DeleteMapping("/{id}/candidates/{candidateId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<Void> removeCandidate(
            @PathVariable Long id,
            @PathVariable Long candidateId,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        candidateService.removeCandidate(id, candidateId, actor);
        return ApiResponse.ok("Candidate removed", null);
    }

    @PostMapping("/{id}/eligibility")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ResponseEntity<ApiResponse<List<EligibilityRecordResponse>>> assignEligibility(
            @PathVariable Long id,
            @Valid @RequestBody EligibilityAssignRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        List<EligibilityRecordResponse> assigned = eligibilityService.assignVoters(id, request.voterIds(), actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Eligible voters assigned", assigned));
    }

    @GetMapping("/{id}/eligibility")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<List<EligibilityRecordResponse>> listEligibility(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(eligibilityService.listForElection(id, actor));
    }

    @DeleteMapping("/{id}/eligibility/{voterId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<Void> revokeEligibility(
            @PathVariable Long id,
            @PathVariable Long voterId,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        eligibilityService.revokeEligibility(id, voterId, actor);
        return ApiResponse.ok("Eligibility revoked", null);
    }

    @GetMapping("/{id}/polling-stations")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<List<PollingStationResponse>> listPollingStations(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(pollingStationService.listForElection(id, actor));
    }

    @PostMapping("/{id}/polling-stations")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ResponseEntity<ApiResponse<PollingStationResponse>> createPollingStation(
            @PathVariable Long id,
            @Valid @RequestBody PollingStationCreateRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        PollingStationResponse created = pollingStationService.createStation(id, request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Polling station created and officer assigned", created));
    }

    @PatchMapping("/{id}/polling-stations/{stationId}/officer")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<PollingStationResponse> assignPollingStationOfficer(
            @PathVariable Long id,
            @PathVariable Long stationId,
            @Valid @RequestBody StationOfficerAssignRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Polling Officer assigned to station",
                pollingStationService.assignOfficer(id, stationId, request.assignedOfficerId(), actor));
    }

    @PatchMapping("/{id}/polling-stations/{stationId}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<PollingStationResponse> updatePollingStationStatus(
            @PathVariable Long id,
            @PathVariable Long stationId,
            @RequestParam PollingStationStatus status,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Polling station status updated",
                pollingStationService.updateStatus(id, stationId, status, actor));
    }

    @PostMapping("/{id}/polling-stations/assign-voters")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<List<EligibilityRecordResponse>> assignVotersToPollingStation(
            @PathVariable Long id,
            @Valid @RequestBody StationVoterAssignRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Voters assigned to polling station",
                eligibilityService.assignVotersToStation(id, request, actor));
    }

    @DeleteMapping("/{id}/polling-stations/voters/{voterId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<Void> unassignVoterFromPollingStation(
            @PathVariable Long id,
            @PathVariable Long voterId,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        eligibilityService.unassignVoterFromStation(id, voterId, actor);
        return ApiResponse.ok("Voter removed from polling station assignment", null);
    }
}
