package com.research.experimentplatform.dto;

public record AttentionCheckQuestionResultDTO(
        Long questionId,
        String questionText,
        long responses,
        long correct,
        double passRate
) {
}
