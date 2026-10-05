package com.research.experimentplatform.model;

// Ciclo de vida de una solicitud para ser representante verificado de una organizacion.
public enum VerificationRequestStatus {

    // Creada, pero falta confirmar el correo institucional o subir el documento firmado.
    AWAITING_REQUIREMENTS,

    // Correo confirmado y documento subido: en la cola de revision de Epistelaris.
    UNDER_REVIEW,

    // Epistelaris la ha aprobado: la persona es representante activo de la organizacion.
    APPROVED,

    REJECTED,

    // Aprobada en su dia, pero Epistelaris ha retirado la autorizacion.
    REVOKED,

    // Retirada por el propio solicitante antes de resolverse.
    WITHDRAWN;

    public boolean isLive() {
        return this == AWAITING_REQUIREMENTS || this == UNDER_REVIEW;
    }
}
