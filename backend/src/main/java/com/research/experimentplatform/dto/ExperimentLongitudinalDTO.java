package com.research.experimentplatform.dto;

import java.util.List;

public record ExperimentLongitudinalDTO(boolean applicable, String reason,
                                         List<LongitudinalQuestionDTO> questions) {

    public static ExperimentLongitudinalDTO notApplicable(String reason) {
        return new ExperimentLongitudinalDTO(false, reason, List.of());
    }
}
