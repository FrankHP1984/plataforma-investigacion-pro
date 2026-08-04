package com.research.experimentplatform.dto;

public record FactorialCellStatsDTO(String measurementKey, Integer questionOrder, String questionText, String groupName,
                                    String factorALevelCode, String factorALevelName,
                                    String factorBLevelCode, String factorBLevelName,
                                    long n, Double mean, Double standardDeviation) {}
