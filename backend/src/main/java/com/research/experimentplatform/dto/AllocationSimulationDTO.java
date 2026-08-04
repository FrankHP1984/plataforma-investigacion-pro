package com.research.experimentplatform.dto;

import java.util.Map;

public record AllocationSimulationDTO(
        Integer sampleSize,
        Map<Long, Integer> assignmentsByGroup,
        Integer maximumAbsoluteDeviation,
        String note
) {}
