package com.research.experimentplatform.dto;

import java.util.Map;

public record FactorialMainEffectDTO(String measurementKey, Integer questionOrder, String questionText,
                                     String factorName, Map<String, Double> levelMeans,
                                     Double maximumMeanDifference) {}
