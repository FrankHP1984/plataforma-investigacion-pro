package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.AllocationAlgorithm;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

public record ConfigureAllocationRequest(
        @NotNull AllocationAlgorithm algorithm,
        @NotNull @Min(2) @Max(100000) Integer plannedSampleSize,
        @NotNull @Size(min = 2, max = 36) Map<Long, @Min(1) @Max(100) Integer> allocationWeights,
        @Size(max = 20) List<@Min(2) @Max(1000) Integer> blockSizes
) {}
