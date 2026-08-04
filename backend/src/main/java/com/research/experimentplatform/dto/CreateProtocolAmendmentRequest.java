package com.research.experimentplatform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

public record CreateProtocolAmendmentRequest(
        @NotNull Long baseVersionId,
        @NotBlank @Size(max = 2000) String reason,
        @Size(max = 500) String title,
        @Size(max = 5000) String summary,
        JsonNode structuredContent
) {}
