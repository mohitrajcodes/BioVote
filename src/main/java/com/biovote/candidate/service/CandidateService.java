package com.biovote.candidate.service;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.candidate.dto.CandidateCreateRequest;
import com.biovote.candidate.dto.CandidateResponse;
import com.biovote.candidate.entity.Candidate;
import com.biovote.candidate.entity.CandidateStatus;
import com.biovote.candidate.repository.CandidateRepository;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.DuplicateResourceException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.election.entity.Election;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.identity.entity.Role;
import com.biovote.security.service.BioVoteUserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CandidateService {

    private final CandidateRepository candidateRepository;
    private final ElectionRepository electionRepository;
    private final AuditService auditService;

    public CandidateService(CandidateRepository candidateRepository,
                            ElectionRepository electionRepository,
                            AuditService auditService) {
        this.candidateRepository = candidateRepository;
        this.electionRepository = electionRepository;
        this.auditService = auditService;
    }

    @Transactional
    public CandidateResponse addCandidate(Long electionId, CandidateCreateRequest request, BioVoteUserPrincipal actor) {
        Election election = findElectionAndVerifyAdminScope(electionId, actor);
        if (!election.getStatus().isEditable()) {
            throw new BusinessRuleException(
                    "Candidates cannot be added after an election has opened or finalized",
                    "ELECTION_IMMUTABLE"
            );
        }

        String name = request.name().trim();
        if (candidateRepository.existsByElectionIdAndNameIgnoreCase(electionId, name)) {
            throw new DuplicateResourceException(
                    "A candidate with this name is already registered in this election",
                    "DUPLICATE_CANDIDATE"
            );
        }

        String memberId = (request.memberIdentifier() != null && !request.memberIdentifier().isBlank())
                ? request.memberIdentifier().trim()
                : null;
        if (memberId != null && candidateRepository.existsByElectionIdAndMemberIdentifierIgnoreCase(electionId, memberId)) {
            throw new DuplicateResourceException(
                    "A candidate with this Student/Employee ID is already registered in this election",
                    "DUPLICATE_CANDIDATE_ID"
            );
        }

        Candidate candidate = new Candidate(
                election,
                name,
                memberId,
                request.department() != null ? request.department().trim() : null,
                request.manifesto(),
                request.profileImagePath(),
                CandidateStatus.ACTIVE
        );
        Candidate saved = candidateRepository.save(candidate);

        auditService.record(actor.getUserId(), election.getOrganization().getId(), actor.getUsername(), "CANDIDATE_ADDED",
                "CANDIDATE", String.valueOf(saved.getId()), AuditOutcome.SUCCESS,
                "electionId=" + electionId + ",name=" + saved.getName());

        return CandidateResponse.from(saved);
    }

    @Transactional
    public CandidateResponse updateCandidate(Long electionId, Long candidateId,
                                             CandidateCreateRequest request, BioVoteUserPrincipal actor) {
        Election election = findElectionAndVerifyAdminScope(electionId, actor);
        if (!election.getStatus().isEditable()) {
            throw new BusinessRuleException(
                    "Candidate details cannot be modified after an election has opened",
                    "ELECTION_IMMUTABLE"
            );
        }

        Candidate candidate = candidateRepository.findByIdAndElectionId(candidateId, electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found in this election"));

        String name = request.name().trim();
        if (!candidate.getName().equalsIgnoreCase(name)
                && candidateRepository.existsByElectionIdAndNameIgnoreCase(electionId, name)) {
            throw new DuplicateResourceException("Another candidate with this name already exists in this election", "DUPLICATE_CANDIDATE");
        }

        String memberId = (request.memberIdentifier() != null && !request.memberIdentifier().isBlank())
                ? request.memberIdentifier().trim()
                : null;
        if (memberId != null
                && (candidate.getMemberIdentifier() == null || !candidate.getMemberIdentifier().equalsIgnoreCase(memberId))
                && candidateRepository.existsByElectionIdAndMemberIdentifierIgnoreCase(electionId, memberId)) {
            throw new DuplicateResourceException("Another candidate with this Student/Employee ID already exists", "DUPLICATE_CANDIDATE_ID");
        }

        candidate.setName(name);
        candidate.setMemberIdentifier(memberId);
        candidate.setDepartment(request.department() != null ? request.department().trim() : null);
        candidate.setManifesto(request.manifesto());
        candidate.setProfileImagePath(request.profileImagePath());

        Candidate saved = candidateRepository.save(candidate);
        auditService.record(actor.getUserId(), election.getOrganization().getId(), actor.getUsername(), "CANDIDATE_UPDATED",
                "CANDIDATE", String.valueOf(saved.getId()), AuditOutcome.SUCCESS,
                "electionId=" + electionId);

        return CandidateResponse.from(saved);
    }

    @Transactional
    public void removeCandidate(Long electionId, Long candidateId, BioVoteUserPrincipal actor) {
        Election election = findElectionAndVerifyAdminScope(electionId, actor);
        if (!election.getStatus().isEditable()) {
            throw new BusinessRuleException(
                    "Candidates cannot be removed after an election has opened",
                    "ELECTION_IMMUTABLE"
            );
        }

        Candidate candidate = candidateRepository.findByIdAndElectionId(candidateId, electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found in this election"));

        candidateRepository.delete(candidate);
        auditService.record(actor.getUserId(), election.getOrganization().getId(), actor.getUsername(), "CANDIDATE_REMOVED",
                "CANDIDATE", String.valueOf(candidateId), AuditOutcome.SUCCESS,
                "electionId=" + electionId + ",name=" + candidate.getName());
    }

    @Transactional(readOnly = true)
    public List<CandidateResponse> listByElection(Long electionId) {
        return candidateRepository.findByElectionIdOrderByIdAsc(electionId).stream()
                .map(CandidateResponse::from)
                .toList();
    }

    private Election findElectionAndVerifyAdminScope(Long electionId, BioVoteUserPrincipal actor) {
        Election election = electionRepository.findByIdWithOrganization(electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found: " + electionId));
        if (actor.getRole() != Role.SUPER_ADMIN
                && !election.getOrganization().getId().equals(actor.getOrganizationId())) {
            throw new UnauthorizedOperationException("Cannot manage candidates for another organization's election");
        }
        return election;
    }
}
