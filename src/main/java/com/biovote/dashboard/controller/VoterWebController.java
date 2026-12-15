package com.biovote.dashboard.controller;

import com.biovote.biometric.service.BiometricService;
import com.biovote.biometric.service.WebAuthnService;
import com.biovote.config.BioVoteProperties;
import com.biovote.eligibility.service.EligibilityService;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.service.VoterService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/voter")
@PreAuthorize("hasRole('VOTER')")
public class VoterWebController {

    private final VoterService voterService;
    private final BiometricService biometricService;
    private final WebAuthnService webAuthnService;
    private final EligibilityService eligibilityService;
    private final BioVoteProperties properties;

    public VoterWebController(VoterService voterService,
                              BiometricService biometricService,
                              WebAuthnService webAuthnService,
                              EligibilityService eligibilityService,
                              BioVoteProperties properties) {
        this.voterService = voterService;
        this.biometricService = biometricService;
        this.webAuthnService = webAuthnService;
        this.eligibilityService = eligibilityService;
        this.properties = properties;
    }

    @GetMapping
    public String dashboard(@AuthenticationPrincipal BioVoteUserPrincipal principal, Model model) {
        model.addAttribute("profile", voterService.getMyProfile(principal.getUserId()));
        model.addAttribute("biometricStatus", biometricService.getStatusForUser(principal.getUserId()));
        model.addAttribute("passkeys", webAuthnService.listPasskeysForUser(principal.getUserId()));
        model.addAttribute("webauthnNotice", BiometricService.WEBAUTHN_NOTICE_BANNER);
        model.addAttribute("webauthnRpId", properties.getWebauthn().getRpId());
        model.addAttribute("eligibleElections", eligibilityService.listEligibleElectionsForUser(principal.getUserId()));
        return "voter/dashboard";
    }
}
