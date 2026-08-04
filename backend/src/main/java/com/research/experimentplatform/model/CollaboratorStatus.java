package com.research.experimentplatform.model;

// Estado de la pertenencia de un investigador al equipo de un experimento. Nadie queda vinculado
// a un experimento sin haberlo aceptado expresamente (mismo patron que GitHub/OSF), asi que solo
// ACTIVE concede permisos reales: el resto de estados son historia del vinculo.
public enum CollaboratorStatus {

    // Invitado pero todavia sin responder. No concede ningun permiso.
    PENDING_INVITE,

    // Invitacion aceptada: es el unico estado que concede permisos.
    ACTIVE,

    // El invitado rechazo la invitacion.
    DECLINED,

    // El investigador principal lo expulso del equipo.
    REMOVED,

    // El propio colaborador abandono el experimento voluntariamente.
    LEFT
}
