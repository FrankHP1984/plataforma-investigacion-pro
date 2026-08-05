package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.ComplianceEvidenceLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComplianceEvidenceLinkRepository extends JpaRepository<ComplianceEvidenceLink, Long> {
    List<ComplianceEvidenceLink> findByItemResultIdOrderByIdAsc(Long itemResultId);
    List<ComplianceEvidenceLink> findByItemResultEvaluationIdOrderByIdAsc(Long evaluationId);
}
