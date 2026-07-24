package com.research.experimentplatform.dto;

public record GroupStatsDTO(
        Long groupId,
        String groupName,
        long enrolled,
        long completed,
        double completionRate
) {
}
