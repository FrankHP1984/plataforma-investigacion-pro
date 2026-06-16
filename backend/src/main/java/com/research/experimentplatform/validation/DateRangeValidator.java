package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Reglas de rango de fechas reutilizadas por distintos dominios (Experiment, Phase).
 */
@Component
public class DateRangeValidator {

    // No es necesario que inicio y fin sean días distintos, pero sí debe haber un margen mínimo
    // razonable entre ambos (p.ej. un pretest y un postest el mismo día, pero no con 2 minutos de diferencia).
    private static final Duration MIN_GAP = Duration.ofHours(1);

    public void validateEndAfterStart(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) return;
        if (Duration.between(start, end).compareTo(MIN_GAP) < 0) {
            throw new BadRequestException(ValidationMessages.FECHA_FIN_POSTERIOR_A_INICIO);
        }
    }

    public void validateEndNotInPast(LocalDateTime end) {
        if (end != null && end.isBefore(LocalDateTime.now())) {
            throw new BadRequestException(ValidationMessages.FECHA_FIN_NO_PASADO);
        }
    }

    public void validateStartNotInPast(LocalDateTime start) {
        if (start != null && start.isBefore(LocalDateTime.now())) {
            throw new BadRequestException(ValidationMessages.FECHA_INICIO_NO_PASADO);
        }
    }
}
