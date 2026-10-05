package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.OrganizationType;

import java.time.LocalDateTime;

// logoUpdatedAt es null si la organizacion no tiene logo; si lo tiene, la interfaz lo pide a
// GET /api/organizations/{id}/logo?v=<logoUpdatedAt> para invalidar la cache al cambiarlo.
public record OrganizationDTO(
        Long id,
        String name,
        OrganizationType type,
        String rorId,
        Long parentOrganizationId,
        String countryCode,
        String website,
        boolean verified,
        LocalDateTime logoUpdatedAt) {
}
