package com.research.experimentplatform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateApiKeyRequest {

    @NotBlank(message = "La etiqueta es obligatoria")
    @Size(max = 100, message = "La etiqueta no puede superar los 100 caracteres")
    private String label;

    public CreateApiKeyRequest() {
    }

    public CreateApiKeyRequest(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }
}
