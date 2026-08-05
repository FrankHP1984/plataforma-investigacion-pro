package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.ApplicabilityDecision;
import com.research.experimentplatform.model.ComplianceStatus;

import java.time.LocalDateTime;
import java.util.List;

public record ComplianceItemResultDTO(
        Long id,
        Long standardItemId,
        String itemCode,
        String itemTitle,
        String requirement,
        ComplianceStatus status,
        ApplicabilityDecision applicabilityDecision,
        String applicabilityJustification,
        String assessedBy,
        LocalDateTime assessedAt,
        List<ComplianceEvidenceDTO> evidence
) {}
