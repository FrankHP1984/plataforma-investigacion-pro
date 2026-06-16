package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record CreateExperimentRequest(
    @NotBlank(message = ValidationMessages.TITULO_OBLIGATORIO)
    @Size(max = 255, message = ValidationMessages.TITULO_MAX_255)
    String title,

    @Size(max = 2000, message = ValidationMessages.DESCRIPCION_MAX_2000)
    String description,

    @NotNull(message = ValidationMessages.TIPO_DISENO_OBLIGATORIO)
    DesignType designType,

    LocalDateTime startDate,
    LocalDateTime endDate,

    @Size(max = 5000, message = ValidationMessages.CONSENT_TEXT_MAX_5000)
    String consentText,

    @Size(max = 5000, message = ValidationMessages.DEBRIEFING_TEXT_MAX_5000)
    String debriefingText
) {}
