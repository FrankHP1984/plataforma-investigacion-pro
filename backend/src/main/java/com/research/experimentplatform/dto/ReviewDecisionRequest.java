package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.Size;

// Decision de un ADMIN de Epistelaris sobre una solicitud de verificacion. La nota es opcional al
// aprobar y obligatoria al rechazar (lo comprueba el servicio), y se envia al solicitante.
public record ReviewDecisionRequest(

        @Size(max = 2000, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String note) {
}
