package com.research.experimentplatform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

public record UpdateProtocolDraftRequest(
        @NotBlank @Size(max = 500) String title,
        @Size(max = 5000) String summary,
        JsonNode structuredContent
) {}
