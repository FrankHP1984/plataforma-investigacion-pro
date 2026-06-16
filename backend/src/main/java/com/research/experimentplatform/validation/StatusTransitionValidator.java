package com.research.experimentplatform.validation;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * Primitiva genérica de máquina de estados: determina si una transición está permitida.
 * Cada dominio (Experiment, Enrollment...) mantiene su propio mapa de transiciones y
 * decide el mensaje de error concreto, para no perder la calidad de los mensajes actuales.
 */
@Component
public class StatusTransitionValidator {

    public <S> boolean isAllowed(S current, S target, Map<S, Set<S>> validTransitions) {
        if (current.equals(target)) {
            return true;
        }
        Set<S> allowed = validTransitions.get(current);
        return allowed != null && allowed.contains(target);
    }
}
