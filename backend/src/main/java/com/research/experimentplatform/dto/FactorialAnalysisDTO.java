package com.research.experimentplatform.dto;

import java.util.List;

public record FactorialAnalysisDTO(boolean applicable, String note,
                                   List<FactorialCellStatsDTO> cells,
                                   List<FactorialEffectsDTO> effects) {
    public static FactorialAnalysisDTO notApplicable(String reason) {
        return new FactorialAnalysisDTO(false, reason, List.of(), List.of());
    }
}
