package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.ConsentVersionStatus;

import java.time.LocalDateTime;

public record ConsentVersionDTO(
        Long id,
        Long experimentId,
        int versionNumber,
        String title,
        String content,
        String contentSha256,
        ConsentVersionStatus status,
        String changeReason,
        boolean requiresReconsent,
        String createdBy,
        LocalDateTime createdAt,
        LocalDateTime publishedAt,
        long acceptanceCount
) {}
