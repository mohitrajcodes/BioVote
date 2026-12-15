package com.biovote.organization.controller;

import com.biovote.common.response.ApiResponse;
import com.biovote.common.response.PageResponse;
import com.biovote.organization.dto.ApplicationDashboardStats;
import com.biovote.organization.dto.ManualVerificationRequest;
import com.biovote.organization.dto.OrganizationApplicationDetailResponse;
import com.biovote.organization.dto.OrganizationApplicationRequest;
import com.biovote.organization.dto.OrganizationApplicationSummaryResponse;
import com.biovote.organization.entity.ApplicationStatus;
import com.biovote.organization.entity.DocumentType;
import com.biovote.organization.service.OrganizationApplicationService;
import com.biovote.security.service.BioVoteUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class OrganizationApplicationController {

    private final OrganizationApplicationService applicationService;

    public OrganizationApplicationController(OrganizationApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping(value = "/organization-applications", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<OrganizationApplicationDetailResponse>> submit(
            @Valid @RequestPart("application") OrganizationApplicationRequest request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(value = "documentTypes", required = false) List<DocumentType> documentTypes,
            @AuthenticationPrincipal BioVoteUserPrincipal principal
    ) {
        OrganizationApplicationDetailResponse created = applicationService.submitApplication(
                request, files, documentTypes, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Organization application submitted for manual Super Admin review", created));
    }

    @GetMapping("/organization-applications/my")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<OrganizationApplicationSummaryResponse>> myApplications(
            @AuthenticationPrincipal BioVoteUserPrincipal principal
    ) {
        return ApiResponse.ok(applicationService.getMyApplications(principal.getUserId()));
    }

    @GetMapping("/organization-applications/my/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<OrganizationApplicationDetailResponse> myApplicationDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal principal
    ) {
        return ApiResponse.ok(applicationService.getApplicationForApplicant(id, principal.getUserId()));
    }

    @PostMapping(value = "/organization-applications/my/{id}/respond", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<OrganizationApplicationDetailResponse> respondToInfoRequest(
            @PathVariable Long id,
            @RequestParam(value = "notes", required = false) String notes,
            @RequestPart(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(value = "documentTypes", required = false) List<DocumentType> documentTypes,
            @AuthenticationPrincipal BioVoteUserPrincipal principal
    ) {
        return ApiResponse.ok("Additional information submitted",
                applicationService.respondWithAdditionalInfo(id, principal.getUserId(), notes, files, documentTypes));
    }

    @PostMapping("/organization-applications/my/{id}/withdraw")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> withdraw(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal principal
    ) {
        applicationService.withdrawApplication(id, principal.getUserId());
        return ApiResponse.ok("Application withdrawn", null);
    }

    @GetMapping("/organization-applications/{appId}/documents/{docId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Resource> downloadDocument(
            @PathVariable Long appId,
            @PathVariable Long docId,
            @AuthenticationPrincipal BioVoteUserPrincipal principal
    ) {
        var download = applicationService.loadDocumentForActor(appId, docId, principal);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + download.filename() + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(download.contentType()))
                .body(download.resource());
    }

    @GetMapping("/super-admin/organization-applications/stats")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<ApplicationDashboardStats> stats(@AuthenticationPrincipal BioVoteUserPrincipal actor) {
        return ApiResponse.ok(applicationService.getDashboardStats(actor));
    }

    @GetMapping("/super-admin/organization-applications")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<PageResponse<OrganizationApplicationSummaryResponse>> search(
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(defaultValue = "submittedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        return ApiResponse.ok(applicationService.searchApplications(actor, status, search, page, size, sortBy, sortDir));
    }

    @GetMapping("/super-admin/organization-applications/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<OrganizationApplicationDetailResponse> detail(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(applicationService.getApplicationDetailForSuperAdmin(id, actor));
    }

    @PostMapping("/super-admin/organization-applications/{id}/under-review")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<OrganizationApplicationDetailResponse> markUnderReview(
            @PathVariable Long id,
            @RequestParam(required = false) String notes,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Application marked UNDER_REVIEW",
                applicationService.markUnderReview(id, notes, actor));
    }

    @PostMapping("/super-admin/organization-applications/{id}/request-info")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<OrganizationApplicationDetailResponse> requestMoreInfo(
            @PathVariable Long id,
            @RequestBody ManualVerificationRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Additional information requested from applicant",
                applicationService.requestMoreInfo(id, request, actor));
    }

    @PostMapping("/super-admin/organization-applications/{id}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<OrganizationApplicationDetailResponse> approve(
            @PathVariable Long id,
            @RequestBody ManualVerificationRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Organization verified, approved, and Organization Admin activated",
                applicationService.approveApplication(id, request, actor));
    }

    @PostMapping("/super-admin/organization-applications/{id}/reject")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<OrganizationApplicationDetailResponse> reject(
            @PathVariable Long id,
            @RequestBody ManualVerificationRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Organization application rejected",
                applicationService.rejectApplication(id, request, actor));
    }
}
