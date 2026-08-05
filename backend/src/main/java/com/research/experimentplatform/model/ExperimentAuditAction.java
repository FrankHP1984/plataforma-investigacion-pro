package com.research.experimentplatform.model;

// Acciones sobre un experimento que quedan registradas en su historial (Fase E del plan).
//
// El plan justifica la auditoria como uno de los dos mecanismos con los que las plataformas
// reales afrontan el riesgo de que un colaborador actue de mala fe: reversibilidad estructural
// (las acciones irreversibles ya estan reservadas al PI) y registro de quien hizo que y cuando.
// Este enum cubre el segundo.
//
// Se registran las decisiones sobre el equipo y la afiliacion institucional, que son las que
// cambian quien tiene acceso al estudio y quien lo respalda.
public enum ExperimentAuditAction {

    // Equipo de investigacion
    COLLABORATOR_INVITED,
    COLLABORATOR_ACCEPTED,
    COLLABORATOR_DECLINED,
    COLLABORATOR_ROLE_CHANGED,
    COLLABORATOR_REMOVED,
    COLLABORATOR_LEFT,
    PRINCIPAL_INVESTIGATOR_TRANSFERRED,

    // Afiliacion institucional
    AFFILIATION_REQUESTED,
    AFFILIATION_APPROVED,
    AFFILIATION_REJECTED,
    AFFILIATION_WITHDRAWN,

    // Roles CRediT (no cambian permisos, pero si la autoria declarada)
    CREDIT_ROLES_UPDATED
}
