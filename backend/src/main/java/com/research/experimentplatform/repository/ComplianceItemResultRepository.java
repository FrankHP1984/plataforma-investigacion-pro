package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.ComplianceItemResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ComplianceItemResultRepository extends JpaRepository<ComplianceItemResult, Long> {
    List<ComplianceItemResult> findByEvaluationIdOrderByStandardItemIdAsc(Long evaluationId);
    Optional<ComplianceItemResult> findByIdAndEvaluationId(Long id, Long evaluationId);
}
