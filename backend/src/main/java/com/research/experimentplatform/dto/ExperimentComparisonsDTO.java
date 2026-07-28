package com.research.experimentplatform.dto;

import java.util.List;

// Respuesta de GET /api/experiments/{id}/stats/comparisons — Bloque III (comparación de grupos y
// condiciones). A diferencia de /stats/overview, esto SÍ depende del designType: applicable/reason
// explican por qué, para que el frontend nunca tenga que consultar designType por su cuenta.
public record ExperimentComparisonsDTO(
        boolean applicable,
        String reason,
        List<ComparisonResultDTO> comparisons
) {
    public static ExperimentComparisonsDTO notApplicable(String reason) {
        return new ExperimentComparisonsDTO(false, reason, List.of());
    }
}
