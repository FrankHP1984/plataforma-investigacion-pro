package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.EthicsReviewStatus;
import com.research.experimentplatform.model.ProtocolVersionStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record EthicsReviewRecordDTO(
        Long id,
        Long experimentId,
        Long protocolVersionId,
        Integer protocolVersionNumber,
        String protocolVersionTitle,
        ProtocolVersionStatus protocolVersionStatus,
        String reviewBody,
        EthicsReviewStatus status,
        String externalReference,
        LocalDate submittedOn,
        LocalDate decisionOn,
        LocalDate expiresOn,
        Integer approvedConsentVersionNumber,
        String justification,
        String notes,
        String evidenceReference,
        String recordedBy,
        LocalDateTime recordedAt,
        boolean decisionClaim,
        String evidenceDisclaimer
) {}
