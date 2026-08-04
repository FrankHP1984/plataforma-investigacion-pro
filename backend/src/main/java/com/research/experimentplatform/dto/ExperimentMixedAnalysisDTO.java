package com.research.experimentplatform.dto;

import java.util.List;

public record ExperimentMixedAnalysisDTO(boolean applicable, String reason,
                                         List<MixedCellStatsDTO> cells,
                                         List<MixedInteractionContrastDTO> interactions) {
    public static ExperimentMixedAnalysisDTO notApplicable(String reason) {
        return new ExperimentMixedAnalysisDTO(false, reason, List.of(), List.of());
    }
}
