package com.research.experimentplatform.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ExperimentIdentificationDTO(
        Long experimentId,
        String internalIdentifier,
        String protocolIdentifier,
        String acronym,
        String publicTitle,
        String scientificTitle,
        String briefSummary,
        LocalDateTime lastUpdatedAt,
        boolean structurallyComplete,
        List<String> missingFields
) {}
