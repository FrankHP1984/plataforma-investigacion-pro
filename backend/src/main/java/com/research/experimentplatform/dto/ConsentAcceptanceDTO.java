package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.ConsentAcceptanceMethod;

import java.time.LocalDateTime;

public record ConsentAcceptanceDTO(
        Long enrollmentId,
        Long consentVersionId,
        int versionNumber,
        ConsentAcceptanceMethod method,
        String acceptedContentSha256,
        LocalDateTime acceptedAt
) {}
