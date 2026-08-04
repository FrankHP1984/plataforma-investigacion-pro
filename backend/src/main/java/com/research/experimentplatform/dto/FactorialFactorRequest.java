package com.research.experimentplatform.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record FactorialFactorRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull @Size(min = 2, max = 6) List<@Valid MixedFactorLevelRequest> levels
) {}
