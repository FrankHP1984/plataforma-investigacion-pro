package com.research.experimentplatform.dto;

import java.util.List;

public record ExperimentQualitativeDTO(boolean applicable, String reason,
                                        List<TextQuestionStatsDTO> questions) {

    public static ExperimentQualitativeDTO notApplicable(String reason) {
        return new ExperimentQualitativeDTO(false, reason, List.of());
    }
}
