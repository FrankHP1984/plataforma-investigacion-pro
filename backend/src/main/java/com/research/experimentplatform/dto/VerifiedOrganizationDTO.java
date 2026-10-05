package com.research.experimentplatform.dto;

import java.time.LocalDateTime;

// Entidad verificada que respalda un estudio, tal como se muestra al participante. logoUpdatedAt
// es null si no tiene logo; si lo tiene, sirve para construir la URL del logo y su version.
public record VerifiedOrganizationDTO(
        Long id,
        String name,
        String website,
        LocalDateTime logoUpdatedAt) {
}
