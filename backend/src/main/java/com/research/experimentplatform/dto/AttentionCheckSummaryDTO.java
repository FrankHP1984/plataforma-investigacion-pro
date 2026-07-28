package com.research.experimentplatform.dto;

import java.util.List;

// Resumen de calidad de dato basado en las preguntas marcadas como attentionCheck. Explota un
// campo que ya existía en el modelo (Question.attentionCheck/expectedAnswer) pero que hasta
// ahora no se usaba para ningún cálculo.
public record AttentionCheckSummaryDTO(
        long totalAttentionCheckQuestions,
        long totalResponses,
        long totalCorrect,
        double overallPassRate,
        List<AttentionCheckQuestionResultDTO> byQuestion
) {
}
