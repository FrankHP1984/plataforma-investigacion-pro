package com.research.experimentplatform.dto;

import java.time.LocalDateTime;

public record ComplianceEvidenceDTO(
        Long id,
        String entityType,
        String entityId,
        String uri,
        String description,
        String createdBy,
        LocalDateTime createdAt
) {}
