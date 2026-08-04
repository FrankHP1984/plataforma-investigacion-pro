package com.research.experimentplatform.dto;

public record MixedCellStatsDTO(String measurementKey, String questionText, String groupName,
                                String conditionCode, String conditionName,
                                long n, Double mean, Double standardDeviation) {
}
