package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.ConsentVersionStatus;
import com.research.experimentplatform.model.ProtocolVersionStatus;

import java.time.LocalDateTime;

public record ConsentVersionDTO(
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
        ConsentVersionStatus status,
        String changeReason,
        boolean requiresReconsent,
        String createdBy,
        LocalDateTime createdAt,
        LocalDateTime publishedAt,
        long acceptanceCount
) {}
