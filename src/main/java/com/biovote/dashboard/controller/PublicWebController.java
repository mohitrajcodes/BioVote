package com.biovote.dashboard.controller;

import com.biovote.common.exception.BioVoteException;
import com.biovote.election.service.ElectionService;
import com.biovote.organization.dto.OrganizationApplicationRequest;
import com.biovote.organization.entity.DocumentType;
import com.biovote.organization.entity.OrganizationType;
import com.biovote.organization.service.OrganizationApplicationService;
import com.biovote.organization.service.OrganizationService;
import com.biovote.results.dto.ElectionResultsResponse;
import com.biovote.results.service.ResultsService;
import com.biovote.security.dto.RegisterRequest;
import com.biovote.security.service.AuthService;
import com.biovote.security.service.BioVoteUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class PublicWebController {

    private final OrganizationService organizationService;
    private final OrganizationApplicationService applicationService;
    private final ElectionService electionService;
    private final ResultsService resultsService;
    private final AuthService authService;

    public PublicWebController(OrganizationService organizationService,
                               OrganizationApplicationService applicationService,
                               ElectionService electionService,
                               ResultsService resultsService,
                               AuthService authService) {
        this.organizationService = organizationService;
        this.applicationService = applicationService;
        this.electionService = electionService;
        this.resultsService = resultsService;
        this.authService = authService;
    }

    @GetMapping("/")
    public String home(@AuthenticationPrincipal BioVoteUserPrincipal principal, Model model) {
        model.addAttribute("publishedElections", electionService.listPublishedElectionsForActor(principal));
        model.addAttribute("organizations", organizationService.listActive());
        return "index";
    }

    @GetMapping("/login")
    public String login() {
        return "auth/login";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        if (!model.containsAttribute("registerForm")) {
            model.addAttribute("registerForm", new RegisterRequest("", "", "", "", "", null, "", "", ""));
        }
        model.addAttribute("organizations", organizationService.listActive());
        return "auth/register";
    }

    @PostMapping("/register")
    public String registerSubmit(
            @Valid @ModelAttribute("registerForm") RegisterRequest request,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("organizations", organizationService.listActive());
            return "auth/register";
        }
        try {
            authService.registerVoter(request);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Registration submitted successfully! Your account is now PENDING administrator verification.");
            return "redirect:/login";
        } catch (BioVoteException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("organizations", organizationService.listActive());
            return "auth/register";
        }
    }

    @GetMapping("/register-organization")
    public String registerOrganizationForm(Model model) {
        if (!model.containsAttribute("orgForm")) {
            model.addAttribute("orgForm", new OrganizationApplicationRequest(
                    "", OrganizationType.EDUCATIONAL_INSTITUTION, "", "", "", "", "", "", "", "", "",
                    "", "", "", "", "", "", "", "", ""
            ));
        }
        model.addAttribute("organizationTypes", OrganizationType.values());
        model.addAttribute("documentTypes", DocumentType.values());
        return "organization/register";
    }

    @PostMapping("/register-organization")
    public String registerOrganizationSubmit(
            @Valid @ModelAttribute("orgForm") OrganizationApplicationRequest request,
            BindingResult bindingResult,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(value = "documentTypes", required = false) List<DocumentType> documentTypes,
            @AuthenticationPrincipal BioVoteUserPrincipal principal,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("organizationTypes", OrganizationType.values());
            model.addAttribute("documentTypes", DocumentType.values());
            return "organization/register";
        }
        try {
            var created = applicationService.submitApplication(request, files, documentTypes, principal);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Organization application submitted! Reference Number: " + created.applicationReference()
                            + ". Your application is PENDING manual Super Admin verification. Sign in with your representative email to track status.");
            return principal != null ? "redirect:/org-applications/my" : "redirect:/login";
        } catch (BioVoteException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("organizationTypes", OrganizationType.values());
            model.addAttribute("documentTypes", DocumentType.values());
            return "organization/register";
        }
    }

    @GetMapping("/results")
    public String listPublishedResults(@AuthenticationPrincipal BioVoteUserPrincipal principal, Model model) {
        model.addAttribute("elections", electionService.listPublishedElectionsForActor(principal));
        return "results/list";
    }

    @GetMapping("/results/{electionId}")
    public String viewElectionResults(
            @PathVariable Long electionId,
            @AuthenticationPrincipal BioVoteUserPrincipal principal,
            Model model
    ) {
        ElectionResultsResponse results = resultsService.getResults(electionId, principal);
        model.addAttribute("results", results);
        return "results/detail";
    }

    @org.springframework.web.bind.annotation.RequestMapping("/access-denied")
    public String accessDenied(jakarta.servlet.http.HttpServletResponse response) {
        response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN);
        return "error/access-denied";
    }
}
