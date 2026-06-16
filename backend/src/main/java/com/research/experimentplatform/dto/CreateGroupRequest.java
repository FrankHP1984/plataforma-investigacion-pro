package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateGroupRequest {

    @NotBlank(message = ValidationMessages.NOMBRE_GRUPO_OBLIGATORIO)
    @Size(max = 100, message = ValidationMessages.NOMBRE_GRUPO_MAX_100)
    private String name;

    @Size(max = 500, message = ValidationMessages.DESCRIPCION_GRUPO_MAX_500)
    private String description;

    @Size(max = 20, message = ValidationMessages.COLOR_MAX_20)
    private String color;

    public CreateGroupRequest() {
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
}
