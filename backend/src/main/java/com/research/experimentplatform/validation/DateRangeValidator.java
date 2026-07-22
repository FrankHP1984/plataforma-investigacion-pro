package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Reglas de rango de fechas reutilizadas por distintos dominios (Experiment, Phase).
 */
@Component
public class DateRangeValidator {

    public void validateEndAfterStart(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) return;
        if (!end.isAfter(start)) {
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
