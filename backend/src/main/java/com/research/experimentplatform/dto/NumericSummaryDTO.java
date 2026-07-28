package com.research.experimentplatform.dto;

// Descriptivos de una variable numérica (preguntas NUMBER/SCALE). Los campos estadísticos
// son null cuando n es insuficiente para calcularlos (p. ej. desviación típica con n < 2).
public record NumericSummaryDTO(
        long n,
        Double mean,
        Double median,
        Double stdDev,
        Double min,
        Double max,
        Double skewness,
        Double kurtosis,
        // Valores fuera de 1.5x el rango intercuartílico respecto a Q1/Q3 (regla de Tukey).
        long outlierCount
) {
}
