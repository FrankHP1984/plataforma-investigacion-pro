package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record UpdateExperimentRequest(
    @Size(min = 1, max = 255, message = ValidationMessages.TITULO_ENTRE_1_Y_255)
    String title,

    @Size(max = 2000, message = ValidationMessages.DESCRIPCION_MAX_2000)
    String description,

    DesignType designType,
    LocalDateTime startDate,
    LocalDateTime endDate,
    ExperimentStatus status,

    @Size(max = 5000, message = ValidationMessages.CONSENT_TEXT_MAX_5000)
    String consentText,

    @Size(max = 5000, message = ValidationMessages.DEBRIEFING_TEXT_MAX_5000)
    String debriefingText
) {}
