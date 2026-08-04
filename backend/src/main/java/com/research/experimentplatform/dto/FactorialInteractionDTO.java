package com.research.experimentplatform.dto;

import java.util.Map;

public record FactorialInteractionDTO(String measurementKey, Integer questionOrder, String questionText,
                                      String factorAName, String factorBName,
                                      Map<String, Double> marginalCellMeans,
                                      Double maximumDifferenceInDifferences) {}
