package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.ComplianceEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ComplianceEvaluationRepository extends JpaRepository<ComplianceEvaluation, Long> {
    Optional<ComplianceEvaluation> findByIdAndExperimentId(Long id, Long experimentId);
    Optional<ComplianceEvaluation> findByProtocolVersionIdAndStandardDefinitionIdAndCurrentTrue(
            Long protocolVersionId, Long standardDefinitionId);
    List<ComplianceEvaluation> findByExperimentIdOrderByCreatedAtDesc(Long experimentId);
}
