package com.research.experimentplatform.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppEnvironmentTest {

    @Test
    void sinVariable_seAsumeProduccionConElBancoDePruebasApagado() {
        AppEnvironment env = new AppEnvironment("");
        assertTrue(env.isProduction());
        assertFalse(env.isTestBenchEnabled());
        assertTrue(new AppEnvironment(null).isProduction());
    }

    @Test
    void stagingYLocal_activanElBancoDePruebas() {
        assertEquals(AppEnvironment.Name.STAGING, new AppEnvironment(" Staging ").name());
        assertTrue(new AppEnvironment("staging").isTestBenchEnabled());
        assertTrue(new AppEnvironment("local").isTestBenchEnabled());
    }

    @Test
    void valorDesconocido_impideArrancar() {
        assertThrows(IllegalStateException.class, () -> new AppEnvironment("prod"));
    }
}
