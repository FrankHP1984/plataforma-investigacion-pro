package com.research.experimentplatform.dto;

import jakarta.validation.constraints.NotNull;

public record CreateComplianceEvaluationRequest(
        @NotNull Long protocolVersionId,
        @NotNull Long standardDefinitionId
) {}
