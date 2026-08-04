package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.OrganizationType;
import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Alta manual de una organizacion que no esta (todavia) en el catalogo precargado desde ROR.
// Queda marcada como verified = false hasta que el mecanismo de reclamacion/aprobacion a nivel
// de organizacion (Fase C del plan) confirme quien la administra.
public class CreateOrganizationRequest {

    @NotBlank(message = ValidationMessages.NOMBRE_ORGANIZACION_OBLIGATORIO)
    @Size(max = 300, message = ValidationMessages.NOMBRE_ORGANIZACION_MAX_300)
    private String name;

    @NotNull(message = ValidationMessages.TIPO_ORGANIZACION_OBLIGATORIO)
    private OrganizationType type;

    private String countryCode;

    private String website;

    private Long parentOrganizationId;

    public CreateOrganizationRequest() {
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public OrganizationType getType() { return type; }
    public void setType(OrganizationType type) { this.type = type; }

    public String getCountryCode() { return countryCode; }
    public void setCountryCode(String countryCode) { this.countryCode = countryCode; }

    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }

    public Long getParentOrganizationId() { return parentOrganizationId; }
    public void setParentOrganizationId(Long parentOrganizationId) { this.parentOrganizationId = parentOrganizationId; }
}
