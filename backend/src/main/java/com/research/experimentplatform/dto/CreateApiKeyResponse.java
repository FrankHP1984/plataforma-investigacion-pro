package com.research.experimentplatform.dto;

import java.time.LocalDateTime;

// El campo "token" solo existe en esta respuesta, en el momento de creación.
// No se puede recuperar después: ni la BD ni ningún endpoint vuelven a exponerlo.
public record CreateApiKeyResponse(
        Long id,
        String label,
        String token,
        String prefix,
        LocalDateTime createdAt
) {
}
