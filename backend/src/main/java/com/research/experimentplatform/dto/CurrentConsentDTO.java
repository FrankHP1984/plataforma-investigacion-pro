package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.ProtocolVersionStatus;

import java.time.LocalDateTime;

public record CurrentConsentDTO(
        Long id,
        Long experimentId,
        Long protocolVersionId,
        Integer protocolVersionNumber,
        String protocolVersionTitle,
        ProtocolVersionStatus protocolVersionStatus,
        int versionNumber,
        String title,
        String content,
        String contentSha256,
        boolean requiresReconsent,
        LocalDateTime publishedAt
) {}
