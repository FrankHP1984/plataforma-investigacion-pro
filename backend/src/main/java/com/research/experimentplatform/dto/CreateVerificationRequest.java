package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Datos con los que un investigador solicita ser representante verificado de una organizacion.
// El documento firmado se adjunta despues, en una peticion aparte (multipart).
public record CreateVerificationRequest(

        @NotBlank(message = ValidationMessages.VERIFICACION_CORREO_OBLIGATORIO)
        @Email(message = ValidationMessages.VERIFICACION_CORREO_INVALIDO)
        @Size(max = 320, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String institutionalEmail,

        @NotBlank(message = ValidationMessages.VERIFICACION_CARGO_OBLIGATORIO)
        @Size(max = 200, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String position,

        @Size(max = 200, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String department,

        @NotBlank(message = ValidationMessages.VERIFICACION_JUSTIFICACION_OBLIGATORIA)
        @Size(max = 2000, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String justification,

        // Ficha de la persona en la web de la entidad, si existe: ayuda a quien revisa.
        @Size(max = 500, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String profileUrl) {
}
