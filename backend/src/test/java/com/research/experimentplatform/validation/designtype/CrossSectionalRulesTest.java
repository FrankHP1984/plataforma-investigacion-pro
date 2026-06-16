package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Phase;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrossSectionalRulesTest {

    private final CrossSectionalRules rules = new CrossSectionalRules();

    @Test
    void type_devuelveCrossSectional() {
        assertEquals(DesignType.CROSS_SECTIONAL, rules.type());
    }

    @Test
    void validateStructureForActivation_unaFase_noLanza() {
        assertDoesNotThrow(() -> rules.validateStructureForActivation(
                new Experiment(), List.of(new Phase()), Collections.emptyList()));
    }

    @Test
    void validateStructureForActivation_sinFases_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () -> rules.validateStructureForActivation(
                new Experiment(), Collections.emptyList(), Collections.emptyList()));
    }

    @Test
    void validateStructureForActivation_dosFases_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () -> rules.validateStructureForActivation(
                new Experiment(), List.of(new Phase(), new Phase()), Collections.emptyList()));
    }

    @Test
    void esTimeGatedPeroNoUsaLineaTemporalUnica() {
        assertTrue(rules.isTimeGated());
        assertFalse(rules.usesSingleTimeline());
    }
}
