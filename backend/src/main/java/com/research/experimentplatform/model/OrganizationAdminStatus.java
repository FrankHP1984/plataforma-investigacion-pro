package com.research.experimentplatform.model;

// Estado de un administrador de organizacion (Fase D). Solo ACTIVE concede la autoridad de
// aprobar o rechazar afiliaciones en nombre de la institucion.
public enum OrganizationAdminStatus {

    // Sin autoridad. Es el estado de los administradores heredados de la antigua reclamacion
    // automatica por dominio (V27), que no pasaron por la verificacion de Epistelaris.
    PENDING,

    // Representante autorizado por Epistelaris: puede resolver las solicitudes de afiliacion de
    // esa organizacion y gestionar su logo.
    ACTIVE,

    // Autorizacion retirada por Epistelaris.
    REVOKED
}
