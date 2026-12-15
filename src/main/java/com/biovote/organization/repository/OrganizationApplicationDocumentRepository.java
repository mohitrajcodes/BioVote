package com.biovote.organization.repository;

import com.biovote.organization.entity.OrganizationApplicationDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrganizationApplicationDocumentRepository extends JpaRepository<OrganizationApplicationDocument, Long> {
    List<OrganizationApplicationDocument> findByApplicationIdOrderByUploadedAtAsc(Long applicationId);

    Optional<OrganizationApplicationDocument> findByIdAndApplicationId(Long id, Long applicationId);
}
