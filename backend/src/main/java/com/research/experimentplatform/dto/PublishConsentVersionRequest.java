package com.research.experimentplatform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PublishConsentVersionRequest(
        @jakarta.validation.constraints.NotNull(message = "La versión del protocolo es obligatoria")
        @jakarta.validation.constraints.Positive(message = "La versión del protocolo debe ser positiva")
        Long protocolVersionId,

        @NotBlank(message = "El título del consentimiento es obligatorio")
        @Size(max = 255, message = "El título no puede superar los 255 caracteres")
        String title,

        @NotBlank(message = "El contenido del consentimiento es obligatorio")
        @Size(max = 20000, message = "El consentimiento no puede superar los 20000 caracteres")
        String content,

        @Size(max = 1000, message = "El motivo del cambio no puede superar los 1000 caracteres")
        String changeReason,

        boolean requiresReconsent
) {}
