package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotNull;

// Solicitud del investigador principal para afiliar su experimento a una organizacion del
// catalogo. La organizacion debe existir ya: darla de alta es un paso previo (Fase A).
public record RequestAffiliationRequest(

        @NotNull(message = ValidationMessages.AFILIACION_ORGANIZACION_OBLIGATORIA)
        Long organizationId) {
}
