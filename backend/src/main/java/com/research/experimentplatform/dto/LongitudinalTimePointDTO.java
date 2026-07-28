package com.research.experimentplatform.dto;

public record LongitudinalTimePointDTO(Long phaseId, String phaseName, Integer phaseOrder,
                                        NumericSummaryDTO summary) {
}
