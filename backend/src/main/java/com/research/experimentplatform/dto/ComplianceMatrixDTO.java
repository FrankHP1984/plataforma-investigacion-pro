package com.research.experimentplatform.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ComplianceMatrixDTO(
        Long evaluationId,
        Long experimentId,
        Long protocolVersionId,
        Long standardDefinitionId,
        String standardCode,
        String standardVersion,
        int revisionNumber,
        Long previousEvaluationId,
        boolean current,
        String changeReason,
        String createdBy,
        LocalDateTime createdAt,
        String assessmentDisclaimer,
        List<ComplianceItemResultDTO> items
) {}
