package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.ConsentDataDispositionDeclaration;

import java.time.LocalDateTime;

public record ConsentWithdrawalDTO(
        Long id,
        Long enrollmentId,
        Long participantId,
        Long consentAcceptanceId,
        Long consentVersionId,
        Integer consentVersionNumber,
        ConsentDataDispositionDeclaration dataDispositionDeclaration,
        String reason,
        LocalDateTime withdrawnAt,
        boolean automaticDataDeletionPerformed,
        boolean requiresHumanOrLegalReview,
        String notice
) {}
