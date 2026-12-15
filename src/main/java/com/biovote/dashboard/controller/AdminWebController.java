package com.biovote.dashboard.controller;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.biometric.service.BiometricService;
import com.biovote.candidate.dto.CandidateCreateRequest;
import com.biovote.candidate.service.CandidateService;
import com.biovote.common.exception.BioVoteException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.dashboard.service.DashboardService;
import com.biovote.election.dto.ElectionCreateRequest;
import com.biovote.election.dto.ElectionUpdateRequest;
import com.biovote.election.entity.ElectionCategory;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.entity.ResultVisibility;
import com.biovote.election.service.ElectionService;
import com.biovote.eligibility.dto.StationVoterAssignRequest;
import com.biovote.eligibility.service.EligibilityService;
import com.biovote.identity.entity.Role;
import com.biovote.organization.dto.CreateOrgStaffRequest;
import com.biovote.organization.dto.OrganizationProfileUpdateRequest;
import com.biovote.organization.dto.OrganizationSettingsRequest;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.organization.service.OrganizationService;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.entity.VerificationStatus;
import com.biovote.voter.service.VoterService;
import com.biovote.voting.dto.PollingStationCreateRequest;
import com.biovote.voting.entity.PollingStationStatus;
import com.biovote.voting.service.PollingStationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
public class AdminWebController {

    private final DashboardService dashboardService;
    private final VoterService voterService;
    private final BiometricService biometricService;
    private final ElectionService electionService;
    private final CandidateService candidateService;
    private final EligibilityService eligibilityService;
    private final OrganizationService organizationService;
    private final OrganizationMembershipRepository membershipRepository;
    private final PollingStationService pollingStationService;
    private final AuditService auditService;

    public AdminWebController(DashboardService dashboardService,
                              VoterService voterService,
                              BiometricService biometricService,
                              ElectionService electionService,
                              CandidateService candidateService,
                              EligibilityService eligibilityService,
                              OrganizationService organizationService,
                              OrganizationMembershipRepository membershipRepository,
                              PollingStationService pollingStationService,
                              AuditService auditService) {
        this.dashboardService = dashboardService;
        this.voterService = voterService;
        this.biometricService = biometricService;
        this.electionService = electionService;
        this.candidateService = candidateService;
        this.eligibilityService = eligibilityService;
        this.organizationService = organizationService;
        this.membershipRepository = membershipRepository;
        this.pollingStationService = pollingStationService;
        this.auditService = auditService;
    }

    @GetMapping
    public String dashboard(@AuthenticationPrincipal BioVoteUserPrincipal actor, Model model) {
        model.addAttribute("dashboard", dashboardService.getDashboardView(actor));
        model.addAttribute("isSuperAdmin", actor.getRole() == Role.SUPER_ADMIN);
        return "admin/dashboard";
    }

    @GetMapping("/organization")
    public String organizationProfileAndSettings(
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            @RequestParam(required = false) Long orgId,
            Model model
    ) {
        Long targetOrgId = actor.getRole() == Role.SUPER_ADMIN && orgId != null
                ? orgId
                : actor.getOrganizationId();
        if (targetOrgId == null) {
            return "redirect:/super-admin";
        }
        model.addAttribute("org", organizationService.getByIdForActor(targetOrgId, actor));
        model.addAttribute("settings", organizationService.getSettings(targetOrgId, actor));
        model.addAttribute("staffList", organizationService.listStaff(targetOrgId, actor));
        model.addAttribute("visibilities", ResultVisibility.values());
        return "admin/organization";
    }

    @PostMapping("/organization/profile")
    public String updateOrgProfile(
            @RequestParam(required = false) Long orgId,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String officialWebsite,
            @RequestParam(required = false) String contactPhone,
            @RequestParam(required = false) String address,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String contactEmail,
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            RedirectAttributes redirectAttributes
    ) {
        Long targetOrgId = actor.getRole() == Role.SUPER_ADMIN && orgId != null ? orgId : actor.getOrganizationId();
        try {
            organizationService.updateOwnOrganizationProfile(
                    targetOrgId,
                    new OrganizationProfileUpdateRequest(description, officialWebsite, contactPhone, address, city, state, country, contactEmail),
                    actor
            );
            redirectAttributes.addFlashAttribute("successMessage", "Organization profile updated.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/organization";
    }

    @PostMapping("/organization/settings")
    public String updateOrgSettings(
            @RequestParam(required = false) Long orgId,
            @RequestParam ResultVisibility defaultResultVisibility,
            @RequestParam(defaultValue = "false") boolean allowPublicResults,
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            RedirectAttributes redirectAttributes
    ) {
        Long targetOrgId = actor.getRole() == Role.SUPER_ADMIN && orgId != null ? orgId : actor.getOrganizationId();
        try {
            organizationService.updateSettings(
                    targetOrgId,
                    new OrganizationSettingsRequest(defaultResultVisibility, allowPublicResults),
                    actor
            );
            redirectAttributes.addFlashAttribute("successMessage", "Result visibility settings updated.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/organization";
    }

    @PostMapping("/organization/polling-officers")
    public String addPollingOfficer(
            @RequestParam(required = false) Long orgId,
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam String memberIdentifier,
            @RequestParam String department,
            @RequestParam String designation,
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            RedirectAttributes redirectAttributes
    ) {
        Long targetOrgId = actor.getRole() == Role.SUPER_ADMIN && orgId != null ? orgId : actor.getOrganizationId();
        try {
            organizationService.provisionPollingOfficerForOwnOrg(
                    targetOrgId,
                    new CreateOrgStaffRequest(fullName, email, password, memberIdentifier, department, designation, Role.POLLING_OFFICER),
                    actor
            );
            redirectAttributes.addFlashAttribute("successMessage", "Polling Officer provisioned for your organization.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/organization";
    }

    @GetMapping("/voters")
    public String voters(
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            @RequestParam(required = false) VerificationStatus status,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Model model
    ) {
        Long orgId = actor.getRole() == Role.SUPER_ADMIN ? null : actor.getOrganizationId();
        model.addAttribute("votersPage", voterService.searchVoters(actor, orgId, status, department, search, page, 15, sortBy, sortDir));
        model.addAttribute("departments", voterService.getDepartments(actor.getOrganizationId()));
        model.addAttribute("statuses", VerificationStatus.values());
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedDepartment", department);
        model.addAttribute("search", search);
        model.addAttribute("sortBy", sortBy);
        model.addAttribute("sortDir", sortDir);
        return "admin/voters";
    }

    @GetMapping("/voters/{id}")
    public String voterDetail(@PathVariable Long id, @AuthenticationPrincipal BioVoteUserPrincipal actor, Model model) {
        model.addAttribute("voter", voterService.getVoterDetail(id, actor));
        return "admin/voter-detail";
    }

    @PostMapping("/voters/{id}/approve")
    public String approveVoter(@PathVariable Long id,
                               @AuthenticationPrincipal BioVoteUserPrincipal actor,
                               RedirectAttributes redirectAttributes) {
        try {
            voterService.approveVoter(id, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Voter approved and activated.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/voters";
    }

    @PostMapping("/voters/{id}/reject")
    public String rejectVoter(@PathVariable Long id,
                              @RequestParam(required = false) String reason,
                              @AuthenticationPrincipal BioVoteUserPrincipal actor,
                              RedirectAttributes redirectAttributes) {
        try {
            voterService.rejectVoter(id, reason, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Voter registration rejected.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/voters";
    }

    @PostMapping("/voters/{id}/suspend")
    public String suspendVoter(@PathVariable Long id,
                               @RequestParam(required = false) String reason,
                               @AuthenticationPrincipal BioVoteUserPrincipal actor,
                               RedirectAttributes redirectAttributes) {
        try {
            voterService.suspendVoter(id, reason, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Voter account suspended.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/voters/" + id;
    }

    @PostMapping("/voters/{id}/reactivate")
    public String reactivateVoter(@PathVariable Long id,
                                  @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                  RedirectAttributes redirectAttributes) {
        try {
            voterService.reactivateVoter(id, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Voter account reactivated.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/voters/" + id;
    }

    @PostMapping("/voters/{id}/reset-biometric")
    public String resetBiometric(@PathVariable Long id,
                                 @RequestParam String reason,
                                 @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                 RedirectAttributes redirectAttributes) {
        try {
            biometricService.resetEnrollment(id, reason, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Biometric enrollment reset. Voter may now re-enroll.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/voters/" + id;
    }

    @GetMapping("/elections")
    public String listElections(
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            @RequestParam(required = false) ElectionStatus status,
            @RequestParam(required = false) String search,
            Model model
    ) {
        Long orgId = actor.getRole() == Role.SUPER_ADMIN ? null : actor.getOrganizationId();
        model.addAttribute("elections", electionService.listElections(orgId, status, search));
        model.addAttribute("statuses", ElectionStatus.values());
        model.addAttribute("categories", ElectionCategory.values());
        model.addAttribute("visibilities", ResultVisibility.values());
        model.addAttribute("organizations", organizationService.listActive());
        model.addAttribute("selectedStatus", status);
        model.addAttribute("search", search);
        return "admin/elections";
    }

    @PostMapping("/elections")
    public String createElection(
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            @RequestParam(required = false) Long organizationId,
            @RequestParam String title,
            @RequestParam(required = false) String description,
            @RequestParam ElectionCategory category,
            @RequestParam String startTime,
            @RequestParam String endTime,
            @RequestParam(required = false) String timeZone,
            @RequestParam(required = false) Integer utcOffsetMinutes,
            @RequestParam(required = false) ResultVisibility resultVisibility,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Instant start = parseLocalDateTime(startTime, timeZone, utcOffsetMinutes);
            Instant end = parseLocalDateTime(endTime, timeZone, utcOffsetMinutes);
            var created = electionService.createElection(
                    new ElectionCreateRequest(organizationId, title, description, category, start, end, resultVisibility),
                    actor
            );
            redirectAttributes.addFlashAttribute("successMessage", "Election created in DRAFT status.");
            return "redirect:/admin/elections/" + created.id();
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/admin/elections";
        }
    }

    @GetMapping("/elections/{id}")
    public String electionDetail(@PathVariable Long id,
                                 @RequestParam(required = false) String voterSearch,
                                 @RequestParam(required = false, defaultValue = "ALL") String stationFilter,
                                 @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                 Model model) {
        var election = electionService.getElectionDetailForActor(id, actor);
        var eligibilityList = eligibilityService.listForElection(id, actor);
        var verifiedVoters = voterService.listVerifiedVotersForOrg(election.organizationId());

        var assignedIds = eligibilityList.stream()
                .map(e -> e.voterId())
                .collect(java.util.stream.Collectors.toSet());
        var unassignedVerified = verifiedVoters.stream()
                .filter(v -> !assignedIds.contains(v.voterId()))
                .toList();

        var pollingStations = pollingStationService.listForElection(id, actor);
        var orgOfficers = membershipRepository.findActivePollingOfficersByOrganizationId(election.organizationId());
        var assignedOfficerIds = pollingStations.stream()
                .map(ps -> ps.assignedOfficerId())
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());

        var unassignedStationVoters = eligibilityList.stream()
                .filter(e -> e.pollingStationId() == null)
                .toList();
        long assignedStationVoterCount = eligibilityList.size() - unassignedStationVoters.size();

        String normalizedSearch = voterSearch == null ? "" : voterSearch.trim().toLowerCase();
        var filteredEligibilityList = eligibilityList.stream()
                .filter(e -> {
                    if (!normalizedSearch.isEmpty()) {
                        boolean matches = e.fullName().toLowerCase().contains(normalizedSearch)
                                || e.memberIdentifier().toLowerCase().contains(normalizedSearch)
                                || e.department().toLowerCase().contains(normalizedSearch);
                        if (!matches) {
                            return false;
                        }
                    }
                    if ("UNASSIGNED".equals(stationFilter)) {
                        return e.pollingStationId() == null;
                    }
                    if ("ASSIGNED".equals(stationFilter)) {
                        return e.pollingStationId() != null;
                    }
                    if (stationFilter != null && stationFilter.startsWith("STATION:")) {
                        try {
                            long sid = Long.parseLong(stationFilter.substring("STATION:".length()));
                            return java.util.Objects.equals(e.pollingStationId(), sid);
                        } catch (NumberFormatException ignored) {
                            return true;
                        }
                    }
                    return true;
                })
                .toList();

        model.addAttribute("election", election);
        model.addAttribute("eligibilityList", eligibilityList);
        model.addAttribute("filteredEligibilityList", filteredEligibilityList);
        model.addAttribute("unassignedStationVoters", unassignedStationVoters);
        model.addAttribute("totalEligibleCount", eligibilityList.size());
        model.addAttribute("assignedStationVoterCount", assignedStationVoterCount);
        model.addAttribute("unassignedStationVoterCount", unassignedStationVoters.size());
        model.addAttribute("voterSearch", voterSearch != null ? voterSearch : "");
        model.addAttribute("stationFilter", stationFilter);
        model.addAttribute("unassignedVoters", unassignedVerified);
        model.addAttribute("pollingStations", pollingStations);
        model.addAttribute("orgOfficers", orgOfficers);
        model.addAttribute("assignedOfficerIds", assignedOfficerIds);
        model.addAttribute("categories", ElectionCategory.values());
        model.addAttribute("visibilities", ResultVisibility.values());
        return "admin/election-detail";
    }

    @PostMapping("/elections/{id}/polling-stations")
    public String createPollingStation(@PathVariable Long id,
                                       @RequestParam String stationCode,
                                       @RequestParam String stationName,
                                       @RequestParam(required = false) String location,
                                       @RequestParam(required = false) Long assignedOfficerId,
                                       @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                       RedirectAttributes redirectAttributes) {
        try {
            pollingStationService.createStation(
                    id,
                    new PollingStationCreateRequest(stationCode, stationName, location, assignedOfficerId),
                    actor
            );
            redirectAttributes.addFlashAttribute("successMessage",
                    assignedOfficerId != null
                            ? "Polling station created and assigned to Polling Officer."
                            : "Polling station created. Assign a Polling Officer before opening the election.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/polling-stations/{stationId}/officer")
    public String assignStationOfficer(@PathVariable Long id,
                                       @PathVariable Long stationId,
                                       @RequestParam Long assignedOfficerId,
                                       @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                       RedirectAttributes redirectAttributes) {
        try {
            pollingStationService.assignOfficer(id, stationId, assignedOfficerId, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Polling Officer assigned to station.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/polling-stations/assign-voters")
    public String assignVotersToStation(@PathVariable Long id,
                                        @RequestParam(required = false) Long pollingStationId,
                                        @RequestParam(required = false) List<Long> voterIds,
                                        @RequestParam(defaultValue = "false") boolean confirmReassignment,
                                        @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                        RedirectAttributes redirectAttributes) {
        if (pollingStationId == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Select a target polling station.");
            return "redirect:/admin/elections/" + id;
        }
        if (voterIds == null || voterIds.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Select at least one eligible voter to assign.");
            return "redirect:/admin/elections/" + id;
        }
        try {
            var assigned = eligibilityService.assignVotersToStation(
                    id,
                    new StationVoterAssignRequest(pollingStationId, voterIds, confirmReassignment),
                    actor
            );
            redirectAttributes.addFlashAttribute("successMessage",
                    assigned.size() + " eligible voter(s) assigned to polling station.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/polling-stations/voters/{voterId}/move")
    public String moveVoterStation(@PathVariable Long id,
                                   @PathVariable Long voterId,
                                   @RequestParam Long targetStationId,
                                   @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                   RedirectAttributes redirectAttributes) {
        try {
            eligibilityService.assignVotersToStation(
                    id,
                    new StationVoterAssignRequest(targetStationId, List.of(voterId), true),
                    actor
            );
            redirectAttributes.addFlashAttribute("successMessage", "Voter reassigned to the selected polling station.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/polling-stations/voters/{voterId}/unassign")
    public String unassignVoterStation(@PathVariable Long id,
                                       @PathVariable Long voterId,
                                       @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                       RedirectAttributes redirectAttributes) {
        try {
            eligibilityService.unassignVoterFromStation(id, voterId, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Voter removed from polling station assignment.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/polling-stations/{stationId}/status")
    public String togglePollingStationStatus(@PathVariable Long id,
                                             @PathVariable Long stationId,
                                             @RequestParam PollingStationStatus status,
                                             @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                             RedirectAttributes redirectAttributes) {
        try {
            pollingStationService.updateStatus(id, stationId, status, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Polling station status updated to " + status + ".");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/update")
    public String updateElection(@PathVariable Long id,
                                 @RequestParam String title,
                                 @RequestParam(required = false) String description,
                                 @RequestParam ElectionCategory category,
                                 @RequestParam String startTime,
                                 @RequestParam String endTime,
                                 @RequestParam(required = false) String timeZone,
                                 @RequestParam(required = false) Integer utcOffsetMinutes,
                                 @RequestParam(required = false) ResultVisibility resultVisibility,
                                 @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                 RedirectAttributes redirectAttributes) {
        try {
            electionService.updateElection(
                    id,
                    new ElectionUpdateRequest(title, description, category,
                            parseLocalDateTime(startTime, timeZone, utcOffsetMinutes),
                            parseLocalDateTime(endTime, timeZone, utcOffsetMinutes),
                            resultVisibility),
                    actor
            );
            redirectAttributes.addFlashAttribute("successMessage", "Election details updated.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/candidates")
    public String addCandidate(@PathVariable Long id,
                               @RequestParam String name,
                               @RequestParam(required = false) String memberIdentifier,
                               @RequestParam(required = false) String department,
                               @RequestParam(required = false) String manifesto,
                               @AuthenticationPrincipal BioVoteUserPrincipal actor,
                               RedirectAttributes redirectAttributes) {
        try {
            candidateService.addCandidate(
                    id,
                    new CandidateCreateRequest(name, memberIdentifier, department, manifesto, null),
                    actor
            );
            redirectAttributes.addFlashAttribute("successMessage", "Candidate added to election.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/candidates/{candidateId}/remove")
    public String removeCandidate(@PathVariable Long id,
                                  @PathVariable Long candidateId,
                                  @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                  RedirectAttributes redirectAttributes) {
        try {
            candidateService.removeCandidate(id, candidateId, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Candidate removed.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/eligibility")
    public String assignEligibility(@PathVariable Long id,
                                    @RequestParam(required = false) List<Long> voterIds,
                                    @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                    RedirectAttributes redirectAttributes) {
        if (voterIds == null || voterIds.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Select at least one verified voter to assign.");
            return "redirect:/admin/elections/" + id;
        }
        try {
            eligibilityService.assignVoters(id, voterIds, actor);
            redirectAttributes.addFlashAttribute("successMessage", voterIds.size() + " voter(s) assigned as eligible.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/eligibility/{voterId}/remove")
    public String revokeEligibility(@PathVariable Long id,
                                    @PathVariable Long voterId,
                                    @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                    RedirectAttributes redirectAttributes) {
        try {
            eligibilityService.revokeEligibility(id, voterId, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Voter eligibility removed.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/schedule")
    public String scheduleElection(@PathVariable Long id,
                                   @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                   RedirectAttributes redirectAttributes) {
        try {
            electionService.scheduleElection(id, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Election scheduled.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/open")
    public String openElection(@PathVariable Long id,
                               @AuthenticationPrincipal BioVoteUserPrincipal actor,
                               RedirectAttributes redirectAttributes) {
        try {
            electionService.openElection(id, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Election is now OPEN for voting.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/close")
    public String closeElection(@PathVariable Long id,
                                @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                RedirectAttributes redirectAttributes) {
        try {
            electionService.closeElection(id, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Election has been CLOSED.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/publish")
    public String publishResults(@PathVariable Long id,
                                 @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                 RedirectAttributes redirectAttributes) {
        try {
            electionService.publishResults(id, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Election results are now published.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @PostMapping("/elections/{id}/cancel")
    public String cancelElection(@PathVariable Long id,
                                 @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                 RedirectAttributes redirectAttributes) {
        try {
            electionService.cancelElection(id, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Election cancelled.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/elections/" + id;
    }

    @GetMapping("/audit-logs")
    public String auditLogs(
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) AuditOutcome outcome,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            Model model
    ) {
        if (actor.getRole() != Role.SUPER_ADMIN && actor.getOrganizationId() == null) {
            throw new UnauthorizedOperationException("Organization scope missing");
        }
        Long scopedOrgId = actor.getRole() == Role.SUPER_ADMIN ? null : actor.getOrganizationId();
        model.addAttribute("logsPage", auditService.search(scopedOrgId, action, entityType, outcome, search, page, 25));
        model.addAttribute("outcomes", AuditOutcome.values());
        model.addAttribute("action", action);
        model.addAttribute("entityType", entityType);
        model.addAttribute("selectedOutcome", outcome);
        model.addAttribute("search", search);
        return "admin/audit-logs";
    }

    static Instant parseLocalDateTime(String input, String timeZone, Integer utcOffsetMinutes) {
        String trimmed = input == null ? "" : input.trim();
        try {
            return OffsetDateTime.parse(trimmed).toInstant();
        } catch (DateTimeParseException ignored) {
        }
        ZoneId zone = resolveClientZone(timeZone, utcOffsetMinutes);
        return LocalDateTime.parse(trimmed).atZone(zone).toInstant();
    }

    private static ZoneId resolveClientZone(String timeZone, Integer utcOffsetMinutes) {
        if (timeZone != null && !timeZone.isBlank()) {
            try {
                return ZoneId.of(timeZone.trim());
            } catch (Exception ignored) {
            }
        }
        if (utcOffsetMinutes != null && utcOffsetMinutes >= -1080 && utcOffsetMinutes <= 1080) {
            return ZoneOffset.ofTotalSeconds(utcOffsetMinutes * 60);
        }
        return ZoneId.systemDefault();
    }
}
