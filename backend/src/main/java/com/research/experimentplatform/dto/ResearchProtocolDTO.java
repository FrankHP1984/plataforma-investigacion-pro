package com.research.experimentplatform.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ResearchProtocolDTO(
        Long id,
        Long experimentId,
        String createdBy,
        LocalDateTime createdAt,
        List<ProtocolVersionDTO> versions
) {}
