package com.biovote.voting.controller;

import com.biovote.biometric.dto.PasskeyAuthenticationOptionsResponse;
import com.biovote.common.response.ApiResponse;
import com.biovote.eligibility.service.EligibilityService;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voting.dto.AuthorizeVotingRequest;
import com.biovote.voting.dto.AuthorizeVotingResponse;
import com.biovote.voting.dto.BallotReceiptResponse;
import com.biovote.voting.dto.BoothCheckRequest;
import com.biovote.voting.dto.BoothCheckResponse;
import com.biovote.voting.dto.PollingStationResponse;
import com.biovote.voting.dto.RevokeAuthorizationRequest;
import com.biovote.voting.dto.StationVoterRollResponse;
import com.biovote.voting.dto.SubmitBallotRequest;
import com.biovote.voting.service.PollingStationService;
import com.biovote.voting.service.VotingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/voting")
public class VotingController {

    private final VotingService votingService;
    private final PollingStationService pollingStationService;
    private final EligibilityService eligibilityService;

    public VotingController(VotingService votingService,
                            PollingStationService pollingStationService,
                            EligibilityService eligibilityService) {
        this.votingService = votingService;
        this.pollingStationService = pollingStationService;
        this.eligibilityService = eligibilityService;
    }

    @GetMapping("/stations/my")
    @PreAuthorize("hasRole('POLLING_OFFICER')")
    public ApiResponse<List<PollingStationResponse>> myAssignedStations(
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(pollingStationService.listAllAssignedForOfficer(actor));
    }

    @GetMapping("/stations/{stationId}/voters")
    @PreAuthorize("hasRole('POLLING_OFFICER')")
    public ApiResponse<StationVoterRollResponse> stationAssignedVoters(
            @PathVariable Long stationId,
            @RequestParam(required = false) String search,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(eligibilityService.getStationVoterRollForOfficer(stationId, search, actor));
    }

    @PostMapping("/booth-check")
    @PreAuthorize("hasRole('POLLING_OFFICER')")
    public ApiResponse<BoothCheckResponse> checkBoothEligibility(
            @Valid @RequestBody BoothCheckRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(votingService.checkBoothEligibility(request, actor));
    }

    @PostMapping("/biometric/options")
    @PreAuthorize("hasRole('POLLING_OFFICER')")
    public ApiResponse<PasskeyAuthenticationOptionsResponse> createBiometricChallenge(
            @Valid @RequestBody BoothCheckRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            HttpServletRequest httpRequest
    ) {
        String sessionId = httpRequest.getSession(true).getId();
        return ApiResponse.ok(votingService.initiateBoothBiometricChallenge(request, actor, sessionId));
    }

    @PostMapping("/authorize")
    @PreAuthorize("hasRole('POLLING_OFFICER')")
    public ApiResponse<AuthorizeVotingResponse> authorize(
            @Valid @RequestBody AuthorizeVotingRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            HttpServletRequest httpRequest
    ) {
        String sessionId = httpRequest.getSession(true).getId();
        return ApiResponse.ok("Voting authorization issued",
                votingService.authorizeVoting(request, actor, sessionId));
    }

    @PostMapping("/ballots")
    @PreAuthorize("hasRole('POLLING_OFFICER')")
    public ResponseEntity<ApiResponse<BallotReceiptResponse>> submitBallot(
            @Valid @RequestBody SubmitBallotRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            HttpServletRequest httpRequest
    ) {
        String sessionId = httpRequest.getSession(true).getId();
        BallotReceiptResponse receipt = votingService.submitBallot(request, actor, sessionId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Anonymous ballot accepted", receipt));
    }

    @PostMapping("/authorizations/revoke")
    @PreAuthorize("hasRole('POLLING_OFFICER')")
    public ApiResponse<Void> revokeAuthorization(
            @Valid @RequestBody RevokeAuthorizationRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            HttpServletRequest httpRequest
    ) {
        String sessionId = httpRequest.getSession(true).getId();
        votingService.revokeAuthorization(request, actor, sessionId);
        return ApiResponse.ok("Active booth authorization cancelled", null);
    }

    @GetMapping("/receipt/{receiptId}")
    @PreAuthorize("hasAnyRole('POLLING_OFFICER', 'ELECTION_ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<BallotReceiptResponse> verifyReceipt(
            @PathVariable String receiptId,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(votingService.verifyReceipt(receiptId, actor));
    }
}
