package com.research.experimentplatform.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ConfigureFactorial2x2Request(
        @NotBlank @Size(max = 120) String factorAName,
        @NotNull @Size(min = 2, max = 2) List<@Valid MixedFactorLevelRequest> factorALevels,
        @NotBlank @Size(max = 120) String factorBName,
        @NotNull @Size(min = 2, max = 2) List<@Valid MixedFactorLevelRequest> factorBLevels,
        @NotNull Long seed
) {}
