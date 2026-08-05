package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.StandardItemSeverity;

public record StandardItemDTO(
        Long id,
        Long standardDefinitionId,
        String itemCode,
        String title,
        String requirementSummary,
        String rationale,
        String section,
        String evidenceExpectation,
        StandardItemSeverity defaultSeverity,
        String sourceUrl,
        Integer displayOrder
) {}
