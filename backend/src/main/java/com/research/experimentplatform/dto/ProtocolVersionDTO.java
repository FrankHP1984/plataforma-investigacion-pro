package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.ProtocolVersionStatus;
import tools.jackson.databind.JsonNode;

import java.time.LocalDateTime;

public record ProtocolVersionDTO(
        Long id,
        int versionNumber,
        Long baseVersionId,
        ProtocolVersionStatus status,
        String title,
        String summary,
        JsonNode structuredContent,
        String amendmentReason,
        String createdBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String frozenBy,
        LocalDateTime frozenAt
) {}
