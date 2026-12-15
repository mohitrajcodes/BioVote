package com.biovote.results.controller;

import com.biovote.common.response.ApiResponse;
import com.biovote.results.dto.ElectionResultsResponse;
import com.biovote.results.service.ResultsService;
import com.biovote.security.service.BioVoteUserPrincipal;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/elections")
public class ResultsController {

    private final ResultsService resultsService;

    public ResultsController(ResultsService resultsService) {
        this.resultsService = resultsService;
    }

    @GetMapping("/{id}/results")
    public ApiResponse<ElectionResultsResponse> getResults(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        return ApiResponse.ok(resultsService.getResults(id, actor));
    }

    @GetMapping("/{id}/results/export")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ELECTION_ADMIN')")
    public ResponseEntity<String> exportCsv(
            @PathVariable Long id,
            @AuthenticationPrincipal BioVoteUserPrincipal actor
    ) {
        String csv = resultsService.exportResultsCsv(id, actor);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"election-" + id + "-results.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }
}
