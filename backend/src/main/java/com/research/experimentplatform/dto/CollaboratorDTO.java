package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.CollaboratorRole;
import com.research.experimentplatform.model.CollaboratorStatus;
import com.research.experimentplatform.model.CreditRole;

import java.time.LocalDateTime;
import java.util.Set;

// Un miembro del equipo de investigacion de un experimento, tal como se muestra en la pantalla
// "Equipo" y en "Mis invitaciones" (Fase C). userId y displayName son null mientras la invitacion
// apunte a un email que todavia no tiene cuenta en la plataforma.
public record CollaboratorDTO(
        Long id,
        Long experimentId,
        String experimentTitle,
        Long userId,
        String email,
        String displayName,
        CollaboratorRole role,
        CollaboratorStatus status,
        LocalDateTime invitedAt,
        LocalDateTime respondedAt,
        // Contribucion declarada segun CRediT (Fase E). Opcional y sin efecto sobre los permisos.
        Set<CreditRole> creditRoles) {
}
