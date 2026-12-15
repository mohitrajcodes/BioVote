package com.biovote.dashboard.controller;

import com.biovote.biometric.entity.BiometricProviderType;
import com.biovote.biometric.service.BiometricService;
import com.biovote.common.exception.BioVoteException;
import com.biovote.dashboard.service.DashboardService;
import com.biovote.identity.entity.Role;
import com.biovote.organization.dto.CreateOrgStaffRequest;
import com.biovote.organization.dto.ManualVerificationRequest;
import com.biovote.organization.dto.OrganizationCreateRequest;
import com.biovote.organization.dto.OrganizationUpdateRequest;
import com.biovote.organization.entity.ApplicationStatus;
import com.biovote.organization.entity.OrganizationStatus;
import com.biovote.organization.entity.OrganizationType;
import com.biovote.organization.service.OrganizationApplicationService;
import com.biovote.organization.service.OrganizationService;
import com.biovote.security.service.BioVoteUserPrincipal;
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

@Controller
@RequestMapping("/super-admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminWebController {

    private final DashboardService dashboardService;
    private final OrganizationService organizationService;
    private final OrganizationApplicationService applicationService;
    private final BiometricService biometricService;

    public SuperAdminWebController(DashboardService dashboardService,
                                   OrganizationService organizationService,
                                   OrganizationApplicationService applicationService,
                                   BiometricService biometricService) {
        this.dashboardService = dashboardService;
        this.organizationService = organizationService;
        this.applicationService = applicationService;
        this.biometricService = biometricService;
    }

    @GetMapping
    public String dashboard(@AuthenticationPrincipal BioVoteUserPrincipal actor,
                            @RequestParam(required = false) ApplicationStatus appStatus,
                            @RequestParam(required = false) String appSearch,
                            @RequestParam(defaultValue = "0") int appPage,
                            @RequestParam(defaultValue = "submittedAt") String sortBy,
                            @RequestParam(defaultValue = "desc") String sortDir,
                            Model model) {
        model.addAttribute("dashboard", dashboardService.getDashboardView(actor));
        model.addAttribute("organizations", organizationService.listAll());
        model.addAttribute("orgTypes", OrganizationType.values());
        model.addAttribute("providerTypes", BiometricProviderType.values());
        model.addAttribute("appStats", applicationService.getDashboardStats(actor));
        model.addAttribute("applicationsPage",
                applicationService.searchApplications(actor, appStatus, appSearch, appPage, 10, sortBy, sortDir));
        model.addAttribute("appStatuses", ApplicationStatus.values());
        model.addAttribute("selectedAppStatus", appStatus);
        model.addAttribute("appSearch", appSearch);
        model.addAttribute("sortBy", sortBy);
        model.addAttribute("sortDir", sortDir);
        return "super-admin/dashboard";
    }

    @GetMapping("/applications/{id}")
    public String reviewApplication(@PathVariable Long id,
                                    @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                    Model model) {
        model.addAttribute("app", applicationService.getApplicationDetailForSuperAdmin(id, actor));
        return "super-admin/application-review";
    }

    @PostMapping("/applications/{id}/under-review")
    public String markUnderReview(@PathVariable Long id,
                                  @RequestParam(required = false) String notes,
                                  @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                  RedirectAttributes redirectAttributes) {
        try {
            applicationService.markUnderReview(id, notes, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Application marked as UNDER_REVIEW.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/super-admin/applications/" + id;
    }

    @PostMapping("/applications/{id}/request-info")
    public String requestMoreInfo(@PathVariable Long id,
                                  @RequestParam(defaultValue = "false") boolean orgIdentityVerified,
                                  @RequestParam(defaultValue = "false") boolean officialContactConfirmed,
                                  @RequestParam(defaultValue = "false") boolean applicantIdentityReviewed,
                                  @RequestParam(defaultValue = "false") boolean applicantAuthorityConfirmed,
                                  @RequestParam(defaultValue = "false") boolean documentsReviewed,
                                  @RequestParam(required = false) String verificationMethod,
                                  @RequestParam(required = false) String notes,
                                  @RequestParam(required = false) String requestedInfoDetails,
                                  @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                  RedirectAttributes redirectAttributes) {
        try {
            applicationService.requestMoreInfo(id, new ManualVerificationRequest(
                    orgIdentityVerified, officialContactConfirmed, applicantIdentityReviewed,
                    applicantAuthorityConfirmed, documentsReviewed, verificationMethod, notes,
                    requestedInfoDetails, null
            ), actor);
            redirectAttributes.addFlashAttribute("successMessage", "Requested additional information from applicant.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/super-admin/applications/" + id;
    }

    @PostMapping("/applications/{id}/approve")
    public String approveApplication(@PathVariable Long id,
                                     @RequestParam(defaultValue = "false") boolean orgIdentityVerified,
                                     @RequestParam(defaultValue = "false") boolean officialContactConfirmed,
                                     @RequestParam(defaultValue = "false") boolean applicantIdentityReviewed,
                                     @RequestParam(defaultValue = "false") boolean applicantAuthorityConfirmed,
                                     @RequestParam(defaultValue = "false") boolean documentsReviewed,
                                     @RequestParam(required = false) String verificationMethod,
                                     @RequestParam(required = false) String notes,
                                     @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                     RedirectAttributes redirectAttributes) {
        try {
            var approved = applicationService.approveApplication(id, new ManualVerificationRequest(
                    orgIdentityVerified, officialContactConfirmed, applicantIdentityReviewed,
                    applicantAuthorityConfirmed, documentsReviewed, verificationMethod, notes,
                    null, null
            ), actor);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Application approved! Organization '" + approved.organizationName()
                            + "' created (ID #" + approved.approvedOrganizationId()
                            + ") and primary Organization Admin activated.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/super-admin/applications/" + id;
    }

    @PostMapping("/applications/{id}/reject")
    public String rejectApplication(@PathVariable Long id,
                                    @RequestParam(defaultValue = "false") boolean orgIdentityVerified,
                                    @RequestParam(defaultValue = "false") boolean officialContactConfirmed,
                                    @RequestParam(defaultValue = "false") boolean applicantIdentityReviewed,
                                    @RequestParam(defaultValue = "false") boolean applicantAuthorityConfirmed,
                                    @RequestParam(defaultValue = "false") boolean documentsReviewed,
                                    @RequestParam(required = false) String verificationMethod,
                                    @RequestParam(required = false) String notes,
                                    @RequestParam(required = false) String rejectionReason,
                                    @AuthenticationPrincipal BioVoteUserPrincipal actor,
                                    RedirectAttributes redirectAttributes) {
        try {
            applicationService.rejectApplication(id, new ManualVerificationRequest(
                    orgIdentityVerified, officialContactConfirmed, applicantIdentityReviewed,
                    applicantAuthorityConfirmed, documentsReviewed, verificationMethod, notes,
                    null, rejectionReason
            ), actor);
            redirectAttributes.addFlashAttribute("successMessage", "Application rejected. No active organization was created.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/super-admin/applications/" + id;
    }

    @PostMapping("/organizations")
    public String createOrganization(
            @RequestParam String name,
            @RequestParam OrganizationType organizationType,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String address,
            @RequestParam String contactEmail,
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            RedirectAttributes redirectAttributes
    ) {
        try {
            organizationService.createOrganization(
                    new OrganizationCreateRequest(name, organizationType, description, address, contactEmail),
                    actor.getUserId(), actor.getUsername()
            );
            redirectAttributes.addFlashAttribute("successMessage", "Organization created successfully.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/super-admin";
    }

    @PostMapping("/organizations/{id}/toggle-status")
    public String toggleOrganizationStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            RedirectAttributes redirectAttributes
    ) {
        try {
            var org = organizationService.getById(id);
            OrganizationStatus next = org.status() == OrganizationStatus.ACTIVE
                    ? OrganizationStatus.SUSPENDED
                    : OrganizationStatus.ACTIVE;
            organizationService.updateOrganization(
                    id,
                    new OrganizationUpdateRequest(null, null, null, null, null, next),
                    actor.getUserId(), actor.getUsername()
            );
            redirectAttributes.addFlashAttribute("successMessage", "Organization status updated to " + next);
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/super-admin";
    }

    @PostMapping("/organizations/{id}/staff")
    public String provisionStaff(
            @PathVariable Long id,
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam String memberIdentifier,
            @RequestParam String department,
            @RequestParam String designation,
            @RequestParam Role role,
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            RedirectAttributes redirectAttributes
    ) {
        try {
            organizationService.createOrganizationStaff(
                    id,
                    new CreateOrgStaffRequest(fullName, email, password, memberIdentifier, department, designation, role),
                    actor.getUserId(), actor.getUsername()
            );
            redirectAttributes.addFlashAttribute("successMessage", role + " account provisioned successfully.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/super-admin";
    }

    @PostMapping("/biometric-provider")
    public String switchBiometricProvider(
            @RequestParam BiometricProviderType providerType,
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            RedirectAttributes redirectAttributes
    ) {
        try {
            biometricService.setActiveProvider(providerType, actor.getUserId(), actor.getUsername());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Platform biometric provider explicitly set to " + providerType + ".");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/super-admin";
    }
}
