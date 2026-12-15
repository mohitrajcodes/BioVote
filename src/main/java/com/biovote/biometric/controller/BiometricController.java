package com.biovote.biometric.controller;

import com.biovote.biometric.dto.BiometricResetRequest;
import com.biovote.biometric.dto.BiometricStatusResponse;
import com.biovote.biometric.entity.BiometricProviderType;
import com.biovote.biometric.service.BiometricService;
import com.biovote.common.response.ApiResponse;
import com.biovote.security.service.BioVoteUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class BiometricController {

    private final BiometricService biometricService;

    public BiometricController(BiometricService biometricService) {
        this.biometricService = biometricService;
    }

    @GetMapping("/biometrics/status")
    public ApiResponse<BiometricStatusResponse> status(@AuthenticationPrincipal BioVoteUserPrincipal principal) {
        return ApiResponse.ok(biometricService.getStatusForUser(principal.getUserId()));
    }

    @PostMapping("/admin/biometrics/{voterId}/reset")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<Void> resetEnrollment(
            @PathVariable Long voterId,
            @Valid @RequestBody BiometricResetRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal principal
    ) {
        biometricService.resetEnrollment(voterId, request.reason(), principal);
        return ApiResponse.ok("Voter passkey credentials reset. Voter must register a new passkey before voting.", null);
    }

    @PostMapping("/admin/biometrics/provider")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<Void> switchProvider(
            @RequestParam BiometricProviderType providerType,
            @AuthenticationPrincipal BioVoteUserPrincipal principal
    ) {
        biometricService.setActiveProvider(providerType, principal.getUserId(), principal.getUsername());
        return ApiResponse.ok("Active biometric provider updated to " + providerType, null);
    }
}
