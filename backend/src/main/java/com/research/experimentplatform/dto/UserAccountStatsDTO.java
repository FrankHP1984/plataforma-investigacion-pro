package com.research.experimentplatform.dto;

public record UserAccountStatsDTO(
    long experimentsCount,
    long participantsTotal,
    long responsesTotal
) {}
