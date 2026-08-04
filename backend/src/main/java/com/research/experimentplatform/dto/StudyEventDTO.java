package com.research.experimentplatform.dto;

public record StudyEventDTO(Long id, String eventKey, Integer eventOrder,
                            Long phaseId, String phaseName, Integer phaseOrder,
                            String measurementKey, Long groupId, String groupName,
                            Long withinLevelId, String conditionName, String conditionCode) {
}
