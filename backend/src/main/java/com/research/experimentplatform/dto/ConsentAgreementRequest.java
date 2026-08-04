package com.research.experimentplatform.dto;

import jakarta.validation.constraints.AssertTrue;

public record ConsentAgreementRequest(
        @AssertTrue(message = "Debes aceptar el consentimiento informado")
        boolean consentAgreed,
        Long consentVersionId
) {}
