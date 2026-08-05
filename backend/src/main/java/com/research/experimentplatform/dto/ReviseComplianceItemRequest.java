package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.ApplicabilityDecision;
import com.research.experimentplatform.model.ComplianceStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ReviseComplianceItemRequest(
        @NotNull ComplianceStatus status,
        @NotNull ApplicabilityDecision applicabilityDecision,
        @Size(max = 2000) String applicabilityJustification,
        @NotBlank @Size(max = 1000) String changeReason,
        @Valid List<ComplianceEvidenceRequest> evidence
) {}
