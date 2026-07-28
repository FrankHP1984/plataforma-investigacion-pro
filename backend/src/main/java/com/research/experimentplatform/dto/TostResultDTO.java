package com.research.experimentplatform.dto;

// Test de equivalencia (two one-sided tests). El límite por defecto es d=0.2 (efecto pequeño de
// Cohen, convención habitual cuando el investigador no ha especificado su propio umbral de
// equivalencia). equivalent=true cuando el mayor de los dos p-valores unilaterales es < 0.05.
public record TostResultDTO(
        double bound,
        double pLower,
        double pUpper,
        boolean equivalent
) {
}
