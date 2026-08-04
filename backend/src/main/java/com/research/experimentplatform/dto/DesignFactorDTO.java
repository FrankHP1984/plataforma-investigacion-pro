package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.FactorRole;
import com.research.experimentplatform.model.FactorScope;

import java.util.List;

public record DesignFactorDTO(Long id, String name, FactorScope scope, FactorRole role,
                              Integer factorOrder, List<FactorLevelDTO> levels) {
}
