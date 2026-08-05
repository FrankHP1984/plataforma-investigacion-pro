package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.ExperimentAuditAction;

import java.time.LocalDateTime;

// Una entrada del historial de cambios de un experimento (Fase E). actorEmail va como texto y no
// como id de usuario para que el historial siga siendo legible aunque esa cuenta desaparezca.
public record AuditEventDTO(
        Long id,
        String actorEmail,
        ExperimentAuditAction action,
        String targetLabel,
        String details,
        LocalDateTime createdAt) {
}
