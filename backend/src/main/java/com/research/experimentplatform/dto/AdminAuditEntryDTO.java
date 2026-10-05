package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.AdminAction;

import java.time.LocalDateTime;

public record AdminAuditEntryDTO(
        Long id,
        String actorEmail,
        AdminAction action,
        String targetType,
        Long targetId,
        String targetLabel,
        String summary,
        String reason,
        LocalDateTime createdAt) {
}
