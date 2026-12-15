package com.biovote.voter.controller;

import com.biovote.common.response.ApiResponse;
import com.biovote.common.response.PageResponse;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.dto.VoterActionReasonRequest;
import com.biovote.voter.dto.VoterDetailResponse;
import com.biovote.voter.dto.VoterSummaryResponse;
import com.biovote.voter.entity.VerificationStatus;
import com.biovote.voter.service.VoterService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class VoterController {

    private final VoterService voterService;

    public VoterController(VoterService voterService) {
        this.voterService = voterService;
    }

    @GetMapping("/voters/me")
    @PreAuthorize("hasRole('VOTER')")
    public ApiResponse<VoterDetailResponse> getMyProfile(@AuthenticationPrincipal BioVoteUserPrincipal principal) {
        return ApiResponse.ok(voterService.getMyProfile(principal.getUserId()));
    }

    @GetMapping("/admin/voters")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<PageResponse<VoterSummaryResponse>> searchVoters(
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) VerificationStatus status,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        return ApiResponse.ok(voterService.searchVoters(
                actor, organizationId, status, department, search, page, size, sortBy, sortDir));
    }

    @GetMapping("/admin/voters/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<VoterDetailResponse> getVoterDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(voterService.getVoterDetail(id, actor));
    }

    @PatchMapping("/admin/voters/{id}/approve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<VoterDetailResponse> approveVoter(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Voter registration approved", voterService.approveVoter(id, actor));
    }

    @PatchMapping("/admin/voters/{id}/reject")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<VoterDetailResponse> rejectVoter(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) VoterActionReasonRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        String reason = request != null ? request.reason() : null;
        return ApiResponse.ok("Voter registration rejected", voterService.rejectVoter(id, reason, actor));
    }

    @PatchMapping("/admin/voters/{id}/suspend")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<VoterDetailResponse> suspendVoter(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) VoterActionReasonRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        String reason = request != null ? request.reason() : null;
        return ApiResponse.ok("Voter account suspended", voterService.suspendVoter(id, reason, actor));
    }

    @PatchMapping("/admin/voters/{id}/reactivate")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<VoterDetailResponse> reactivateVoter(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Voter account reactivated", voterService.reactivateVoter(id, actor));
    }
}
