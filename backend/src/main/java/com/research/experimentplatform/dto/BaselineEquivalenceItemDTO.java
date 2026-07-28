package com.research.experimentplatform.dto;

// Comparación de un par de grupos en una pregunta numérica de la fase inicial. balanced=true
// cuando |standardizedMeanDiff| < 0.25 (convención habitual de "buen balance" en chequeos de
// covariables; por debajo de eso la diferencia se considera trivial, no un fallo de aleatorización).
public record BaselineEquivalenceItemDTO(
        Long questionId,
        String questionText,
        String groupA,
        String groupB,
        double meanA,
        double meanB,
        Double standardizedMeanDiff,
        boolean balanced
) {
}
