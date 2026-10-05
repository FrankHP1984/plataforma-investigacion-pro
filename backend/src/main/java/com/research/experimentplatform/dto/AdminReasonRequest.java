package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Cuerpo de las acciones del panel que solo necesitan un motivo (suspender, reactivar, retirar).
public record AdminReasonRequest(

        @NotBlank(message = ValidationMessages.ADMIN_MOTIVO_OBLIGATORIO)
        @Size(max = 2000, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String reason) {
}
