package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.AffiliationStatus;

import java.time.LocalDateTime;

// Solicitud de afiliacion de un experimento a una organizacion (Fase D).
//
// organizationHasAdmin permite a la interfaz explicar el caso de la organizacion sin representante:
// una solicitud puede quedarse pendiente indefinidamente porque todavia no existe nadie con
// autoridad para resolverla, y eso conviene decirlo en vez de dejar al investigador esperando.
public record AffiliationDTO(
        Long id,
        Long experimentId,
        String experimentTitle,
        Long organizationId,
        String organizationName,
        boolean organizationVerified,
        boolean organizationHasAdmin,
        AffiliationStatus status,
        String requestedByEmail,
        LocalDateTime requestedAt,
        LocalDateTime decidedAt) {
}
