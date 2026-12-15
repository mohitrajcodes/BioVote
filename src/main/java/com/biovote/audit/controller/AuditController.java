package com.biovote.audit.controller;

import com.biovote.audit.dto.AuditLogResponse;
import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.common.response.ApiResponse;
import com.biovote.common.response.PageResponse;
import com.biovote.identity.entity.Role;
import com.biovote.security.service.BioVoteUserPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/audit-logs")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ApiResponse<PageResponse<AuditLogResponse>> listAuditLogs(
            @AuthenticationPrincipal BioVoteUserPrincipal actor,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) AuditOutcome outcome,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Long scopedOrgId = actor.getRole() == Role.SUPER_ADMIN ? null : actor.getOrganizationId();
        return ApiResponse.ok(auditService.search(scopedOrgId, action, entityType, outcome, search, page, size));
    }
}
