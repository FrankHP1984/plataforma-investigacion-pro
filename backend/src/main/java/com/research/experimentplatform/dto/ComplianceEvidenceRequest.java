package com.research.experimentplatform.dto;

import jakarta.validation.constraints.Size;

public record ComplianceEvidenceRequest(
        @Size(max = 100) String entityType,
        @Size(max = 255) String entityId,
        @Size(max = 2000) String uri,
        @Size(max = 1000) String description
) {}
