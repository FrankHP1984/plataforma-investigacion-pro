package com.research.experimentplatform.dto;

import java.util.List;

// Un contraste de hipótesis concreto: "INDEPENDENT_T_TEST" (2 grupos, BETWEEN_SUBJECTS),
// "ONE_WAY_ANOVA" (3+ grupos, BETWEEN_SUBJECTS) o "PAIRED_T_TEST" (WITHIN_SUBJECTS de 2
// condiciones, o PRETEST_POSTTEST). df2 y tost son null cuando no aplican (ANOVA no tiene un único
// grado de libertad ni un TOST bilateral definido de la misma forma que un t-test de 2 grupos).
// outlierWarning (Fase 10, "multiverse" simplificado) es null si no se detectaron outliers
// (regla de Tukey) en los datos implicados; si no es null, es un aviso de que el resultado podría
// no ser robusto a excluirlos — no un re-análisis completo bajo especificaciones alternativas.
public record ComparisonResultDTO(
        String comparisonType,
        String questionText,
        String measurementKey,
        List<String> groupNames,
        List<Double> means,
        Double testStatistic,
        Double df1,
        Double df2,
        Double pValue,
        Double effectSize,
        String effectSizeType,
        Double effectSizeCiLower,
        Double effectSizeCiUpper,
        TostResultDTO tost,
        String outlierWarning
) {
}
