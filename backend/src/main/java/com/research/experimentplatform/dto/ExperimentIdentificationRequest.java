package com.research.experimentplatform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ExperimentIdentificationRequest(
        @Size(max = 100, message = "El identificador del protocolo no puede superar los 100 caracteres")
        String protocolIdentifier,

        @Size(max = 40, message = "El acrónimo no puede superar los 40 caracteres")
        String acronym,

        @NotBlank(message = "El título público es obligatorio")
        @Size(max = 500, message = "El título público no puede superar los 500 caracteres")
        String publicTitle,

        @NotBlank(message = "El título científico es obligatorio")
        @Size(max = 500, message = "El título científico no puede superar los 500 caracteres")
        String scientificTitle,

        @NotBlank(message = "El resumen breve es obligatorio")
        @Size(max = 5000, message = "El resumen breve no puede superar los 5000 caracteres")
        String briefSummary
) {}
