package com.research.experimentplatform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PublishConsentVersionRequest(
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
