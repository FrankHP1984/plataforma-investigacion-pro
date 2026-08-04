package com.research.experimentplatform.dto;

import java.util.List;

public record MixedInteractionContrastDTO(String measurementKey, String questionText,
                                          List<String> groupNames, List<String> conditionCodes,
                                          Double differenceInDifferences) {
}
