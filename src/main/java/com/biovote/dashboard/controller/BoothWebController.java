package com.biovote.dashboard.controller;

import com.biovote.biometric.provider.BiometricProvider;
import com.biovote.biometric.service.BiometricService;
import com.biovote.config.BioVoteProperties;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voting.dto.PollingStationResponse;
import com.biovote.voting.service.PollingStationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
@RequestMapping("/booth")
@PreAuthorize("hasRole('POLLING_OFFICER')")
public class BoothWebController {

    private final PollingStationService pollingStationService;
    private final BiometricService biometricService;
    private final BioVoteProperties properties;

    public BoothWebController(PollingStationService pollingStationService,
                              BiometricService biometricService,
                              BioVoteProperties properties) {
        this.pollingStationService = pollingStationService;
        this.biometricService = biometricService;
        this.properties = properties;
    }

    @GetMapping
    public String booth(@AuthenticationPrincipal BioVoteUserPrincipal principal,
                        @RequestParam(required = false) Long stationId,
                        Model model) {
        List<PollingStationResponse> activeBooths = pollingStationService.listActiveOpenBoothsForOfficer(principal);
        BiometricProvider activeProvider = biometricService.getActiveProvider();

        Long selectedStationId = null;
        if (stationId != null && activeBooths.stream().anyMatch(s -> s.id().equals(stationId))) {
            selectedStationId = stationId;
        } else if (!activeBooths.isEmpty()) {
            selectedStationId = activeBooths.getFirst().id();
        }

        model.addAttribute("activeBooths", activeBooths);
        model.addAttribute("selectedStationId", selectedStationId);
        model.addAttribute("officerName", principal.getFullName());
        model.addAttribute("activeProvider", activeProvider);
        model.addAttribute("biometricBanner", BiometricService.WEBAUTHN_NOTICE_BANNER);
        model.addAttribute("webauthnRpId", properties.getWebauthn().getRpId());
        return "booth/index";
    }
}
