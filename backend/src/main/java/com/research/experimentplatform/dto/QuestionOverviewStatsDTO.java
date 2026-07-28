package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.QuestionType;

import java.util.Map;

// Estadística descriptiva de una pregunta concreta: overall siempre presente, y desglose por
// grupo cuando el experimento tiene grupos definidos (mapa vacío en caso contrario). Solo uno
// de (overallNumeric, overallFrequencies) es no-nulo, según el tipo de pregunta.
public record QuestionOverviewStatsDTO(
        Long questionId,
        String questionText,
        QuestionType questionType,
        Long phaseId,
        String phaseName,
        long responsesReceived,
        long responsesExpected,
        long missingCount,
        double missingRate,
        NumericSummaryDTO overallNumeric,
        Map<String, NumericSummaryDTO> numericByGroup,
        Map<String, Long> overallFrequencies,
        Map<String, Map<String, Long>> frequenciesByGroup
) {
}
