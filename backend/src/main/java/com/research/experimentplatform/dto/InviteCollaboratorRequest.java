package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.CollaboratorRole;
import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

// Invitacion de un investigador al equipo de un experimento. El rol PRINCIPAL_INVESTIGATOR no se
// admite aqui a proposito: no se concede por invitacion, se transfiere (ver el endpoint de
// transferencia). Esa validacion vive en el servicio, no en una anotacion, para poder devolver un
// mensaje explicativo en lugar de un error de formato.
public record InviteCollaboratorRequest(

        @NotBlank(message = ValidationMessages.COLABORADOR_EMAIL_OBLIGATORIO)
        @Email(message = ValidationMessages.EMAIL_INVALIDO)
        String email,

        @NotNull(message = ValidationMessages.COLABORADOR_ROL_OBLIGATORIO)
        CollaboratorRole role) {
}
