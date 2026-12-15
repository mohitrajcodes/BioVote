package com.biovote.dashboard.controller;

import com.biovote.common.exception.BioVoteException;
import com.biovote.organization.entity.DocumentType;
import com.biovote.organization.service.OrganizationApplicationService;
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
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/org-applications")
@PreAuthorize("isAuthenticated()")
public class OrgApplicationWebController {

    private final OrganizationApplicationService applicationService;

    public OrgApplicationWebController(OrganizationApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping("/my")
    public String myApplications(@AuthenticationPrincipal BioVoteUserPrincipal principal, Model model) {
        model.addAttribute("applications", applicationService.getMyApplications(principal.getUserId()));
        model.addAttribute("principalRole", principal.getRole());
        return "organization/my-applications";
    }

    @GetMapping("/my/{id}")
    public String viewMyApplication(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal principal,
            Model model
    ) {
        model.addAttribute("app", applicationService.getApplicationForApplicant(id, principal.getUserId()));
        model.addAttribute("documentTypes", DocumentType.values());
        return "organization/application-status";
    }

    @PostMapping("/my/{id}/respond")
    public String respondToInfoRequest(
            @PathVariable Long id,
            @RequestParam(value = "notes", required = false) String notes,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(value = "documentTypes", required = false) List<DocumentType> documentTypes,
            @AuthenticationPrincipal BioVoteUserPrincipal principal,
            RedirectAttributes redirectAttributes
    ) {
        try {
            applicationService.respondWithAdditionalInfo(id, principal.getUserId(), notes, files, documentTypes);
            redirectAttributes.addFlashAttribute("successMessage", "Response and supporting documents submitted for review.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/org-applications/my/" + id;
    }

    @PostMapping("/my/{id}/withdraw")
    public String withdraw(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal principal,
            RedirectAttributes redirectAttributes
    ) {
        try {
            applicationService.withdrawApplication(id, principal.getUserId());
            redirectAttributes.addFlashAttribute("successMessage", "Application withdrawn.");
        } catch (BioVoteException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/org-applications/my/" + id;
    }
}
