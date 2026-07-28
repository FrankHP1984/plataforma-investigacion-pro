package com.research.experimentplatform.dto;

import java.util.List;

public record ExperimentPowerDTO(boolean applicable, String reason, List<PowerAnalysisItemDTO> items) {

    public static ExperimentPowerDTO notApplicable(String reason) {
        return new ExperimentPowerDTO(false, reason, List.of());
    }
}
