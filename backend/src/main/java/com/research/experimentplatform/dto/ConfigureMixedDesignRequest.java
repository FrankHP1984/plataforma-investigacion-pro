package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.SequenceMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ConfigureMixedDesignRequest(
        @NotBlank @Size(max = 120) String betweenFactorName,
        @NotBlank @Size(max = 120) String withinFactorName,
        @NotNull @Size(min = 2, max = 12) List<@Valid MixedFactorLevelRequest> withinLevels,
        @NotNull SequenceMethod sequenceMethod,
        @NotNull Long seed
) {
}
