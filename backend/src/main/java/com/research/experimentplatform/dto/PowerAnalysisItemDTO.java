package com.research.experimentplatform.dto;

// Aproximación de Cohen (1988) para alfa=.05 (dos colas) y potencia=.80 — no un cálculo exacto de
// potencia post-hoc con distribuciones no centrales (t/F no central), que exigiría clases de
// Apache Commons Math que no se pueden verificar sin poder compilar en este entorno.
// currentN/recommendedN son "por grupo" para INDEPENDENT_T_TEST y ONE_WAY_ANOVA (asumiendo grupos
// balanceados), y "tamaño de muestra total" para PAIRED_T_TEST (una sola muestra medida dos veces).
public record PowerAnalysisItemDTO(String questionText, String comparisonType, Double effectSize,
                                    String effectSizeType, long currentN, Double recommendedN,
                                    boolean underpowered) {
}
