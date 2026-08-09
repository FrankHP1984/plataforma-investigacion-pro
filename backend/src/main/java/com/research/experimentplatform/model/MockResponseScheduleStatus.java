package com.research.experimentplatform.model;

public enum MockResponseScheduleStatus {
    PENDING,
    INJECTED,
    // Se agotaron los reintentos de inyeccion (ver MockResponseDripService.MAX_ATTEMPTS). Existe
    // para que una respuesta que nunca podra enviarse deje de reintentarse en cada tick y, sobre
    // todo, para que no bloquee indefinidamente el paso del experimento a FINISHED:
    // finishIfComplete solo cuenta las PENDING.
    FAILED
}
