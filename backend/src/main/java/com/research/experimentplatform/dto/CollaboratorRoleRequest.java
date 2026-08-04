package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.CollaboratorRole;
import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotNull;

// Cambio de rol de un colaborador ya activo (Colaborador <-> Visor). El rol de investigador
// principal queda fuera: solo cambia mediante la transferencia explicita.
public record CollaboratorRoleRequest(

        @NotNull(message = ValidationMessages.COLABORADOR_ROL_OBLIGATORIO)
        CollaboratorRole role) {
}
