package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.OrganizationType;
import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Correccion de una organizacion desde el panel. Sustituye todos los campos editables; los que
// lleguen vacios se guardan vacios.
public record AdminUpdateOrganizationRequest(

        @NotBlank(message = ValidationMessages.NOMBRE_ORGANIZACION_OBLIGATORIO)
        @Size(max = 300, message = ValidationMessages.NOMBRE_ORGANIZACION_MAX_300)
        String name,

        @NotNull(message = ValidationMessages.TIPO_ORGANIZACION_OBLIGATORIO)
        OrganizationType type,

        @Size(max = 500, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String website,

        @Size(max = 2, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String countryCode,

        @Size(max = 50, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String rorId,

        Long parentOrganizationId,

        boolean verified,

        @NotBlank(message = ValidationMessages.ADMIN_MOTIVO_OBLIGATORIO)
        @Size(max = 2000, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String reason) {
}
