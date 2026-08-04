package com.research.experimentplatform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MixedFactorLevelRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 80) String code
) {
}
