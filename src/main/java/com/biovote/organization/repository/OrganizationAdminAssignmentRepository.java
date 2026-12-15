package com.biovote.organization.repository;

import com.biovote.organization.entity.OrganizationAdminAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrganizationAdminAssignmentRepository extends JpaRepository<OrganizationAdminAssignment, Long> {
    boolean existsByOrganizationIdAndUserId(Long organizationId, Long userId);

    List<OrganizationAdminAssignment> findByOrganizationId(Long organizationId);
}
