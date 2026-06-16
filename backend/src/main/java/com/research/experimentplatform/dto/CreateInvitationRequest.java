package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record CreateInvitationRequest(
    @NotBlank(message = ValidationMessages.EMAIL_OBLIGATORIO)
    @Email(message = ValidationMessages.EMAIL_INVALIDO)
    String email,

    Long groupId
) {}
