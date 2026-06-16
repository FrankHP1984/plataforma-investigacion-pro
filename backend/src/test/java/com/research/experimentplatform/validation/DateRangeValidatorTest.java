package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DateRangeValidatorTest {

    private final DateRangeValidator dateRangeValidator = new DateRangeValidator();

    @Test
    void validateEndAfterStart_finAntesDeInicio_lanzaBadRequest() {
        LocalDateTime start = LocalDateTime.now();
        assertThrows(BadRequestException.class, () ->
                dateRangeValidator.validateEndAfterStart(start, start.minusMinutes(30)));
    }

    @Test
    void validateEndAfterStart_finIgualAInicio_lanzaBadRequest() {
        LocalDateTime start = LocalDateTime.now();
        assertThrows(BadRequestException.class, () ->
                dateRangeValidator.validateEndAfterStart(start, start));
    }

    @Test
    void validateEndAfterStart_menosDeUnaHoraDeDiferencia_lanzaBadRequest() {
        LocalDateTime start = LocalDateTime.now();
        assertThrows(BadRequestException.class, () ->
                dateRangeValidator.validateEndAfterStart(start, start.plusMinutes(59)));
    }

    @Test
    void validateEndAfterStart_exactamenteUnaHora_noLanza() {
        LocalDateTime start = LocalDateTime.now();
        assertDoesNotThrow(() ->
                dateRangeValidator.validateEndAfterStart(start, start.plusHours(1)));
    }

    @Test
    void validateEndAfterStart_mismoDiaConVariasHorasDeDiferencia_noLanza() {
        LocalDateTime start = LocalDateTime.now().withHour(9).withMinute(0);
        LocalDateTime end = start.withHour(15);
        assertDoesNotThrow(() -> dateRangeValidator.validateEndAfterStart(start, end));
    }

    @Test
    void validateEndAfterStart_diasDistintos_noLanza() {
        LocalDateTime start = LocalDateTime.now();
        assertDoesNotThrow(() ->
                dateRangeValidator.validateEndAfterStart(start, start.plusDays(1)));
    }

    @Test
    void validateEndAfterStart_fechasNulas_noLanza() {
        assertDoesNotThrow(() -> dateRangeValidator.validateEndAfterStart(null, null));
        assertDoesNotThrow(() -> dateRangeValidator.validateEndAfterStart(LocalDateTime.now(), null));
    }

    @Test
    void validateStartNotInPast_inicioEnElPasado_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                dateRangeValidator.validateStartNotInPast(LocalDateTime.now().minusDays(1)));
    }

    @Test
    void validateStartNotInPast_inicioEnElFuturo_noLanza() {
        assertDoesNotThrow(() ->
                dateRangeValidator.validateStartNotInPast(LocalDateTime.now().plusDays(1)));
    }

    @Test
    void validateStartNotInPast_nulo_noLanza() {
        assertDoesNotThrow(() -> dateRangeValidator.validateStartNotInPast(null));
    }
}
