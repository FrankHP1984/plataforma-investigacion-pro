package com.research.experimentplatform.dto;

// Correlación de Pearson entre dos preguntas NUMBER/SCALE (variableAText, variableBText) medidas
// sobre las mismas inscripciones, más una regresión lineal simple derivada analíticamente de r:
// slope (b1), intercept (b0) y rSquared (r², proporción de varianza de B explicada por A).
// pValue es null cuando |r|=1 (correlación perfecta: el test t no está definido) o cuando n<=2.
public record RelationshipResultDTO(String variableAText, String variableBText, long n, Double r,
                                     Double pValue, Double slope, Double intercept, Double rSquared) {
}
