package com.research.experimentplatform.dto;

import java.util.List;

public record FactorialAnalysisDTO(boolean applicable, String note,
                                   List<FactorialCellStatsDTO> cells,
                                   List<FactorialMainEffectDTO> mainEffects,
                                   List<FactorialInteractionDTO> interactions) {
    public static FactorialAnalysisDTO notApplicable(String reason) {
        return new FactorialAnalysisDTO(false, reason, List.of(), List.of(), List.of());
    }
}
