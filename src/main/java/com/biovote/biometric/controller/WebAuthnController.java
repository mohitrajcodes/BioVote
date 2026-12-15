package com.biovote.biometric.controller;

import com.biovote.biometric.dto.PasskeyAuthenticationOptionsResponse;
import com.biovote.biometric.dto.PasskeyCredentialSummaryResponse;
import com.biovote.biometric.dto.PasskeyRegistrationFinishRequest;
import com.biovote.biometric.dto.PasskeyRegistrationOptionsRequest;
import com.biovote.biometric.dto.PasskeyRegistrationOptionsResponse;
import com.biovote.biometric.dto.PasskeyRevokeRequest;
import com.biovote.biometric.service.WebAuthnService;
import com.biovote.common.response.ApiResponse;
import com.biovote.security.service.BioVoteUserPrincipal;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/webauthn")
@PreAuthorize("hasRole('VOTER')")
public class WebAuthnController {

    private final WebAuthnService webAuthnService;

    public WebAuthnController(WebAuthnService webAuthnService) {
        this.webAuthnService = webAuthnService;
    }

    @PostMapping("/register/options")
    public ApiResponse<PasskeyRegistrationOptionsResponse> startRegistration(
            @Valid @RequestBody(required = false) PasskeyRegistrationOptionsRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        String sessionId = httpRequest.getSession(true).getId();
        return ApiResponse.ok(webAuthnService.startRegistration(principal.getUserId(), request, sessionId));
    }

    @PostMapping("/register/finish")
    public ResponseEntity<ApiResponse<PasskeyCredentialSummaryResponse>> finishRegistration(
            @Valid @RequestBody PasskeyRegistrationFinishRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        String sessionId = httpRequest.getSession(true).getId();
        PasskeyCredentialSummaryResponse created = webAuthnService.finishRegistration(
                principal.getUserId(), request, sessionId, principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Passkey registered using device verification", created));
    }

    @GetMapping("/credentials")
    public ApiResponse<List<PasskeyCredentialSummaryResponse>> listMyPasskeys(
            @AuthenticationPrincipal BioVoteUserPrincipal principal
    ) {
        return ApiResponse.ok(webAuthnService.listPasskeysForUser(principal.getUserId()));
    }

    @PostMapping("/credentials/manage-options")
    public ApiResponse<PasskeyAuthenticationOptionsResponse> startManageChallenge(
            @AuthenticationPrincipal BioVoteUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        String sessionId = httpRequest.getSession(true).getId();
        return ApiResponse.ok(webAuthnService.startCredentialManagementChallenge(principal.getUserId(), sessionId));
    }

    @PostMapping("/credentials/{credentialRowId}/revoke")
    public ApiResponse<PasskeyCredentialSummaryResponse> revokePasskey(
            @PathVariable Long credentialRowId,
            @Valid @RequestBody PasskeyRevokeRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        String sessionId = httpRequest.getSession(true).getId();
        PasskeyCredentialSummaryResponse revoked = webAuthnService.revokePasskey(
                principal.getUserId(), credentialRowId, request, sessionId, principal.getUsername());
        return ApiResponse.ok("Passkey revoked", revoked);
    }
}
