package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotBlank;

public record ConfirmEmailCodeRequest(

        @NotBlank(message = ValidationMessages.VERIFICACION_CODIGO_INCORRECTO)
        String code) {
}
