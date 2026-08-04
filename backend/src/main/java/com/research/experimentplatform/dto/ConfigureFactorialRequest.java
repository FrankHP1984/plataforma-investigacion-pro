package com.research.experimentplatform.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ConfigureFactorialRequest(
        @NotNull @Size(min = 2, max = 4) List<@Valid FactorialFactorRequest> factors,
        @NotNull Long seed
) {}
