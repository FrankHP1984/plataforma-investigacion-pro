package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Phase;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LongitudinalRulesTest {

    private final LongitudinalRules rules = new LongitudinalRules();

    @Test
    void type_devuelveLongitudinal() {
        assertEquals(DesignType.LONGITUDINAL, rules.type());
    }

    @Test
    void validateStructureForActivation_menosDeDosFases_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () -> rules.validateStructureForActivation(
                new Experiment(), List.of(new Phase()), Collections.emptyList()));
    }

    @Test
    void validateStructureForActivation_faseSinFecha_lanzaBadRequest() {
        Phase conFecha = new Phase(); conFecha.setStartDate(LocalDateTime.now());
        Phase sinFecha = new Phase();

        assertThrows(BadRequestException.class, () -> rules.validateStructureForActivation(
                new Experiment(), List.of(conFecha, sinFecha), Collections.emptyList()));
    }

    @Test
    void validateStructureForActivation_dosFasesConFecha_noLanza() {
        Phase f1 = new Phase(); f1.setStartDate(LocalDateTime.now());
        Phase f2 = new Phase(); f2.setStartDate(LocalDateTime.now().plusDays(7));

        assertDoesNotThrow(() -> rules.validateStructureForActivation(
                new Experiment(), List.of(f1, f2), Collections.emptyList()));
    }

    @Test
    void esTimeGatedYUsaLineaTemporalUnica() {
        assertTrue(rules.isTimeGated());
        assertTrue(rules.usesSingleTimeline());
    }
}
