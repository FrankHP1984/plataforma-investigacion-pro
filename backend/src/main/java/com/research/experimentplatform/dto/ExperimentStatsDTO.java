package com.research.experimentplatform.dto;

import java.util.List;

public record ExperimentStatsDTO(
        long totalEnrollments,
        long activeEnrollments,
        long completedEnrollments,
        double completionRate,
        List<GroupStatsDTO> byGroup,
        List<PhaseStatsDTO> byPhase
) {
}
