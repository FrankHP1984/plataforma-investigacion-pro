package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DesignTypeRulesRegistryTest {

    private static final DesignTypeRules STUB_RULES = new DesignTypeRules() {
        @Override
        public DesignType type() {
            return DesignType.CROSS_SECTIONAL;
        }

        @Override
        public void validateStructureForActivation(Experiment experiment, List<Phase> phases, List<Group> groups) {
        }
    };

    @Test
    void get_tipoRegistrado_loDevuelve() {
        DesignTypeRulesRegistry registry = new DesignTypeRulesRegistry(List.of(STUB_RULES));

        assertEquals(STUB_RULES, registry.get(DesignType.CROSS_SECTIONAL));
    }

    @Test
    void get_tipoNoRegistrado_lanzaIllegalState() {
        DesignTypeRulesRegistry registry = new DesignTypeRulesRegistry(List.of(STUB_RULES));

        assertThrows(IllegalStateException.class, () -> registry.get(DesignType.LONGITUDINAL));
    }
}
