package com.research.experimentplatform.model;

// Estado de la solicitud de afiliacion de un experimento a una organizacion (Fase D del plan de
// "equipos de investigadores y organizaciones"). Un experimento nunca queda afiliado de forma
// automatica: la autoridad para aceptar la afiliacion es de la organizacion, no del investigador
// que la solicita.
public enum AffiliationStatus {

    // Solicitada por el investigador principal, a la espera de que un administrador de esa
    // organizacion la resuelva. Si la organizacion todavia no tiene administrador, la solicitud
    // permanece aqui sin bloquear el resto del experimento.
    PENDING_APPROVAL,

    // Un administrador de la organizacion la ha aceptado: es la unica situacion en la que el
    // experimento puede presentarse como afiliado a esa institucion.
    APPROVED,

    // Un administrador de la organizacion la ha rechazado.
    REJECTED,

    // El investigador principal retiro la solicitud antes de que se resolviera.
    WITHDRAWN
}
