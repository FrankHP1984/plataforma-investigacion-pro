package com.research.experimentplatform.dto;

import java.util.List;

// Solo aplica cuando el experimento tiene grupos Y hay preguntas numéricas en su fase inicial
// (candidatas a covariable de línea base). Sigue el patrón "applicable + motivo" del contrato de
// API: el frontend nunca decide esto consultando designType, solo lee este campo.
public record BaselineEquivalenceSummaryDTO(
        boolean applicable,
        String reason,
        List<BaselineEquivalenceItemDTO> comparisons
) {
    public static BaselineEquivalenceSummaryDTO notApplicable(String reason) {
        return new BaselineEquivalenceSummaryDTO(false, reason, List.of());
    }
}
