package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.EthicsReviewStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record EthicsReviewRecordRequest(
        @Positive(message = "La versión del protocolo debe ser positiva")
        Long protocolVersionId,
        @Size(max = 500, message = "El organismo o comité no puede superar los 500 caracteres")
        String reviewBody,
        @NotNull(message = "El estado de la revisión ética es obligatorio")
        EthicsReviewStatus status,
        @Size(max = 255, message = "La referencia externa no puede superar los 255 caracteres")
        String externalReference,
        LocalDate submittedOn,
        LocalDate decisionOn,
        LocalDate expiresOn,
        @Positive(message = "La versión del consentimiento debe ser positiva")
        Integer approvedConsentVersionNumber,
        @Size(max = 4000, message = "La justificación no puede superar los 4000 caracteres")
        String justification,
        @Size(max = 4000, message = "Las notas no pueden superar los 4000 caracteres")
        String notes,
        @Size(max = 2000, message = "La referencia documental no puede superar los 2000 caracteres")
        String evidenceReference
) {}
