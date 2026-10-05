package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangeRoleRequest(

        @NotNull(message = ValidationMessages.ADMIN_ROL_NO_ASIGNABLE)
        UserRole role,

        @NotBlank(message = ValidationMessages.ADMIN_MOTIVO_OBLIGATORIO)
        @Size(max = 2000, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String reason) {
}
