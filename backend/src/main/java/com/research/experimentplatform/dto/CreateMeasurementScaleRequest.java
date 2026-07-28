package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public class CreateMeasurementScaleRequest {

    @NotBlank(message = ValidationMessages.NOMBRE_ESCALA_OBLIGATORIO)
    @Size(max = 200, message = ValidationMessages.NOMBRE_ESCALA_MAX_200)
    private String name;

    @NotEmpty(message = ValidationMessages.ESCALA_MINIMO_2_ITEMS)
    @Valid
    private List<ScaleItemRequest> items;

    public CreateMeasurementScaleRequest() {
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public List<ScaleItemRequest> getItems() { return items; }
    public void setItems(List<ScaleItemRequest> items) { this.items = items; }
}
