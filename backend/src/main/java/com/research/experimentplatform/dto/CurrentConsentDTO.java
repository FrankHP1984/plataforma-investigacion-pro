package com.research.experimentplatform.dto;

import java.time.LocalDateTime;

public record CurrentConsentDTO(
        Long id,
        Long experimentId,
        int versionNumber,
        String title,
        String content,
        String contentSha256,
        boolean requiresReconsent,
        LocalDateTime publishedAt
) {}
