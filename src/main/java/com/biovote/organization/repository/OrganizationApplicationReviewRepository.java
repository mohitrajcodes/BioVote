package com.biovote.organization.repository;

import com.biovote.organization.entity.OrganizationApplicationReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OrganizationApplicationReviewRepository extends JpaRepository<OrganizationApplicationReview, Long> {

    @Query("""
            SELECT r FROM OrganizationApplicationReview r
            LEFT JOIN FETCH r.reviewer rev
            WHERE r.application.id = :applicationId
            ORDER BY r.createdAt DESC, r.id DESC
            """)
    List<OrganizationApplicationReview> findByApplicationIdWithReviewer(@Param("applicationId") Long applicationId);
}
