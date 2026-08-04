package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.ConsentDataDispositionDeclaration;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record WithdrawConsentRequest(
        @NotNull ConsentDataDispositionDeclaration dataDispositionDeclaration,
        @Size(max = 1000) String reason
) {}
