package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.AllocationAlgorithm;
import com.research.experimentplatform.model.AllocationPlanStatus;

import java.time.LocalDateTime;
import java.util.List;

public record AllocationPlanDTO(
        Long id,
        Long experimentId,
        Integer version,
        AllocationAlgorithm algorithm,
        AllocationPlanStatus status,
        Integer plannedSampleSize,
        String algorithmVersion,
        List<Integer> blockSizes,
        List<AllocationArmDTO> arms,
        Integer generatedSlots,
        Integer consumedSlots,
        LocalDateTime createdAt,
        LocalDateTime lockedAt,
        String sequenceDigest
) {}
