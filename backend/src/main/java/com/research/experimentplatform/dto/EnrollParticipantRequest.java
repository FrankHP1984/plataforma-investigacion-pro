package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class EnrollParticipantRequest {

    @NotNull(message = ValidationMessages.EXPERIMENTO_ID_OBLIGATORIO)
    private Long experimentId;

    private Long groupId;

    // Requerido cuando el experimento tiene texto de consentimiento
    private Boolean consentAgreed;

    // Debe coincidir con la versión mostrada al participante; evita aceptar un texto distinto.
    private Long consentVersionId;
}
