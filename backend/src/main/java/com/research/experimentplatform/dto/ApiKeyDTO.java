package com.research.experimentplatform.dto;

import java.time.LocalDateTime;

// Nunca incluye el hash ni el token: solo lo necesario para que el usuario reconozca sus claves.
public record ApiKeyDTO(
        Long id,
        String label,
        String prefix,
        LocalDateTime createdAt,
        LocalDateTime lastUsedAt,
        boolean revoked
) {
}
