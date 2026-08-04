package com.research.experimentplatform.dto;

public record FactorialCellDTO(Long id, Integer cellOrder, Long groupId, String groupName,
                               Long factorALevelId, String factorALevelCode, String factorALevelName,
                               Long factorBLevelId, String factorBLevelCode, String factorBLevelName) {}
