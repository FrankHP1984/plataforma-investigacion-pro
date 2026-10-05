package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Fusionar la organizacion de la ruta (duplicada) en targetOrganizationId (la que se conserva).
public record MergeOrganizationRequest(

        @NotNull(message = ValidationMessages.AFILIACION_ORGANIZACION_OBLIGATORIA)
        Long targetOrganizationId,

        @NotBlank(message = ValidationMessages.ADMIN_MOTIVO_OBLIGATORIO)
        @Size(max = 2000, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String reason) {
}
