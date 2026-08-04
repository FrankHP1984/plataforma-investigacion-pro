package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.AllocationEventType;

import java.time.LocalDateTime;

public record AllocationAuditEventDTO(
        Long id,
        AllocationEventType eventType,
        Long enrollmentId,
        String actor,
        String details,
        LocalDateTime occurredAt
) {}
