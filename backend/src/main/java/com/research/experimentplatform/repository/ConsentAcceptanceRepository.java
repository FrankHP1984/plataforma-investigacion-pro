package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.ConsentAcceptance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConsentAcceptanceRepository extends JpaRepository<ConsentAcceptance, Long> {
    boolean existsByEnrollmentIdAndConsentVersionId(Long enrollmentId, Long consentVersionId);
    long countByConsentVersionId(Long consentVersionId);
    List<ConsentAcceptance> findByEnrollmentIdOrderByAcceptedAtDesc(Long enrollmentId);
    Optional<ConsentAcceptance> findFirstByEnrollmentIdOrderByAcceptedAtDesc(Long enrollmentId);

    @Query("""
            select a from ConsentAcceptance a
            join fetch a.consentVersion
            where a.enrollment.experiment.id = :experimentId
            order by a.acceptedAt desc
            """)
    List<ConsentAcceptance> findForExperimentWithVersion(@Param("experimentId") Long experimentId);
}
