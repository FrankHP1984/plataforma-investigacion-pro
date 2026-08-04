package com.research.experimentplatform.dto;

import java.util.List;

public record FactorialCellDTO(Long id, Integer cellOrder, Long groupId, String groupName,
                               List<FactorialCellLevelDTO> levels) {}
