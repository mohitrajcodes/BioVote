package com.biovote.organization.controller;

import com.biovote.common.response.ApiResponse;
import com.biovote.identity.entity.Role;
import com.biovote.organization.dto.CreateOrgStaffRequest;
import com.biovote.organization.dto.OrganizationCreateRequest;
import com.biovote.organization.dto.OrganizationProfileUpdateRequest;
import com.biovote.organization.dto.OrganizationResponse;
import com.biovote.organization.dto.OrganizationSettingsRequest;
import com.biovote.organization.dto.OrganizationStaffResponse;
import com.biovote.organization.dto.OrganizationUpdateRequest;
import com.biovote.organization.entity.OrganizationSettings;
import com.biovote.organization.service.OrganizationService;
import com.biovote.security.service.BioVoteUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<OrganizationResponse>> create(
            @Valid @RequestBody OrganizationCreateRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal principal
    ) {
        OrganizationResponse created = organizationService.createOrganization(
                request, principal.getUserId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Organization created successfully", created));
    }

    @GetMapping
    public ApiResponse<List<OrganizationResponse>> list(@AuthenticationPrincipal BioVoteUserPrincipal actor) {
        if (actor != null && actor.getRole() == Role.SUPER_ADMIN) {
            return ApiResponse.ok(organizationService.listAll());
        }
        return ApiResponse.ok(organizationService.listActive());
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<OrganizationResponse> getById(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(organizationService.getByIdForActor(id, actor));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<OrganizationResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody OrganizationUpdateRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal principal
    ) {
        return ApiResponse.ok("Organization updated",
                organizationService.updateOrganization(id, request, principal.getUserId(), principal.getUsername()));
    }

    @PatchMapping("/{id}/profile")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<OrganizationResponse> updateOwnProfile(
            @PathVariable Long id,
            @Valid @RequestBody OrganizationProfileUpdateRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Organization profile updated",
                organizationService.updateOwnOrganizationProfile(id, request, actor));
    }

    @GetMapping("/{id}/settings")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<OrganizationSettings> getSettings(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(organizationService.getSettings(id, actor));
    }

    @PatchMapping("/{id}/settings")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<OrganizationSettings> updateSettings(
            @PathVariable Long id,
            @Valid @RequestBody OrganizationSettingsRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok("Organization settings updated",
                organizationService.updateSettings(id, request, actor));
    }

    @GetMapping("/{id}/staff")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<List<OrganizationStaffResponse>> listStaff(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(organizationService.listStaff(id, actor));
    }

    @PostMapping("/{id}/polling-officers")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Long>>> provisionPollingOfficer(
            @PathVariable Long id,
            @Valid @RequestBody CreateOrgStaffRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        Long userId = organizationService.provisionPollingOfficerForOwnOrg(id, request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Polling officer account provisioned", Map.of("userId", userId)));
    }

    @PostMapping("/{id}/staff")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Long>>> createStaff(
            @PathVariable Long id,
            @Valid @RequestBody CreateOrgStaffRequest request,
            @AuthenticationPrincipal BioVoteUserPrincipal principal
    ) {
        Long userId = organizationService.createOrganizationStaff(
                id, request, principal.getUserId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Organization staff user provisioned", Map.of("userId", userId)));
    }
}
