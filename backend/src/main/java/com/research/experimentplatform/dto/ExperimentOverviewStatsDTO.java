package com.research.experimentplatform.dto;

import java.util.List;

// Respuesta de GET /api/experiments/{id}/stats/overview — la pestaña "Resumen", común a
// cualquier tipo de experimento (no depende del designType, solo de qué preguntas existen).
public record ExperimentOverviewStatsDTO(
        long totalEnrollments,
        long completedEnrollments,
        List<QuestionOverviewStatsDTO> questions,
        AttentionCheckSummaryDTO attentionChecks,
        BaselineEquivalenceSummaryDTO baselineEquivalence
) {
}
