package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.EthicsReviewStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record EthicsReviewRecordDTO(
        Long id,
        Long experimentId,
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
