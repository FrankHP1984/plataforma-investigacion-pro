package com.research.experimentplatform.dto;

import java.util.List;

public record ExperimentReliabilityDTO(boolean applicable, String reason, List<ScaleReliabilityDTO> scales) {

    public static ExperimentReliabilityDTO notApplicable(String reason) {
        return new ExperimentReliabilityDTO(false, reason, List.of());
    }
}
