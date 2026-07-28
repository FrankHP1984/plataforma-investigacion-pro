package com.research.experimentplatform.dto;

import java.util.List;

// trendSlope/trendPValue vienen de una regresión OLS de valor~orden de fase sobre TODAS las
// observaciones individuales agrupadas (no por sujeto): una simplificación deliberada de un
// modelo de curva de crecimiento multinivel/mixto, que no está implementado en esta fase.
public record LongitudinalQuestionDTO(Long questionId, String questionText,
                                       List<LongitudinalTimePointDTO> timepoints,
                                       Double trendSlope, Double trendPValue) {
}
