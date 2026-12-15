package com.biovote.election.repository;

import com.biovote.election.entity.Election;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.entity.ResultVisibility;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ElectionRepository extends JpaRepository<Election, Long> {

    @Query("""
            SELECT e FROM Election e
            JOIN FETCH e.organization o
            WHERE (:organizationId IS NULL OR o.id = :organizationId)
              AND (:status IS NULL OR e.status = :status)
              AND (:searchPattern = '' OR LOWER(e.title) LIKE :searchPattern
                   OR LOWER(COALESCE(e.description, '')) LIKE :searchPattern)
            ORDER BY e.startTime DESC, e.id DESC
            """)
    List<Election> searchElections(
            @Param("organizationId") Long organizationId,
            @Param("status") ElectionStatus status,
            @Param("searchPattern") String searchPattern
    );

    @Query("""
            SELECT e FROM Election e
            JOIN FETCH e.organization o
            WHERE e.id = :id
            """)
    Optional<Election> findByIdWithOrganization(@Param("id") Long id);

    @Query("""
            SELECT e FROM Election e
            JOIN FETCH e.organization o
            WHERE e.status = 'RESULTS_PUBLISHED'
              AND e.resultVisibility = :visibility
            ORDER BY e.resultsPublishedAt DESC
            """)
    List<Election> findPublishedByVisibility(@Param("visibility") ResultVisibility visibility);

    @Query("""
            SELECT e FROM Election e
            JOIN FETCH e.organization o
            WHERE e.status = 'RESULTS_PUBLISHED'
              AND o.id = :organizationId
            ORDER BY e.resultsPublishedAt DESC
            """)
    List<Election> findPublishedByOrganizationId(@Param("organizationId") Long organizationId);

    long countByStatus(ElectionStatus status);

    long countByOrganizationIdAndStatus(Long organizationId, ElectionStatus status);

    long countByOrganizationId(Long organizationId);
}
