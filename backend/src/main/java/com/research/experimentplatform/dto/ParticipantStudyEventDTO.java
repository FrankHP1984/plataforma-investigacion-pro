package com.research.experimentplatform.dto;

public record ParticipantStudyEventDTO(Long assignmentId, Long studyEventId, Integer sequenceOrder,
                                       Integer sequenceVariant, Long phaseId, String phaseName,
                                       Integer phaseOrder, String measurementKey,
                                       String conditionName, String conditionCode,
                                       java.time.LocalDateTime startDate,
                                       java.time.LocalDateTime endDate) {
}
