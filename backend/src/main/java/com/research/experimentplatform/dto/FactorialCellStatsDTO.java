package com.research.experimentplatform.dto;

import java.util.List;

public record FactorialCellStatsDTO(String measurementKey, Integer questionOrder, String questionText,
                                    String groupName, List<FactorialCellLevelDTO> levels,
                                    long n, Double mean, Double standardDeviation) {}
