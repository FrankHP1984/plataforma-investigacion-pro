package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.OrganizationType;

import java.time.LocalDateTime;

// Organizacion tal como la ve el panel de administracion: datos del catalogo mas su estado y
// cuanto depende de ella (representantes y afiliaciones), para saber que afecta cada accion.
public record AdminOrganizationDTO(
        Long id,
        String name,
        OrganizationType type,
        String rorId,
        Long parentOrganizationId,
        String parentOrganizationName,
        String countryCode,
        String website,
        boolean verified,
        LocalDateTime logoUpdatedAt,
        String createdByEmail,
        LocalDateTime createdAt,
        LocalDateTime retiredAt,
        String retiredReason,
        Long mergedIntoId,
        String mergedIntoName,
        long activeRepresentatives,
        long approvedAffiliations) {
}
