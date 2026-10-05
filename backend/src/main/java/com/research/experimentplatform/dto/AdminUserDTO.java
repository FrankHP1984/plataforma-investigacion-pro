package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.UserRole;

import java.time.LocalDateTime;

// Lo que el panel de administracion ve de una cuenta: identidad, rol y estado. Del contenido de
// sus estudios, solo cuantos experimentos dirige.
public record AdminUserDTO(
        Long id,
        String email,
        String firstName,
        String lastName,
        UserRole role,
        String institution,
        LocalDateTime createdAt,
        boolean synthetic,
        LocalDateTime suspendedAt,
        String suspendedReason,
        long ownedExperiments) {
}
