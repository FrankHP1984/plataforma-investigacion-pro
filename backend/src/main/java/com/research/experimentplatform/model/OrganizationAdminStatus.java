package com.research.experimentplatform.model;

// Estado de un administrador de organizacion (Fase D). Solo ACTIVE concede la autoridad de
// aprobar o rechazar afiliaciones en nombre de la institucion.
public enum OrganizationAdminStatus {

    // Ha solicitado administrar la organizacion pero todavia no esta confirmado. Reservado para
    // el caso en que la organizacion ya tiene administradores y estos deben avalar al nuevo.
    PENDING,

    // Puede resolver las solicitudes de afiliacion de esa organizacion.
    ACTIVE
}
