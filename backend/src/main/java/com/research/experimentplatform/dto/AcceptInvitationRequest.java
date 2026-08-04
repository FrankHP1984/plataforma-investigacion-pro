package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.AssertTrue;

public record AcceptInvitationRequest(
    @AssertTrue(message = ValidationMessages.CONSENTIMIENTO_OBLIGATORIO)
    boolean consentAgreed,
    String firstName,
    String lastName,
    String birthDate,
    String gender,
    Long consentVersionId
) {
    public AcceptInvitationRequest(boolean consentAgreed, String firstName, String lastName,
                                   String birthDate, String gender) {
        this(consentAgreed, firstName, lastName, birthDate, gender, null);
    }
}
