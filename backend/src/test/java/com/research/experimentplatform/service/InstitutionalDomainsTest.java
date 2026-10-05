package com.research.experimentplatform.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstitutionalDomainsTest {

    @Test
    void domainOf_limpiaProtocoloWwwRutaYPuerto() {
        assertEquals("ucm.es", InstitutionalDomains.domainOf("https://www.ucm.es"));
        assertEquals("ucm.es", InstitutionalDomains.domainOf("http://ucm.es/estudios"));
        assertEquals("ucm.es", InstitutionalDomains.domainOf("https://www.ucm.es:8443/x"));
        assertEquals("web.ub.edu", InstitutionalDomains.domainOf("https://web.ub.edu"));
        assertNull(InstitutionalDomains.domainOf("  "));
        assertNull(InstitutionalDomains.domainOf(null));
    }

    @Test
    void emailBelongsToDomain_aceptaSubdominiosPeroNoDominiosParecidos() {
        assertTrue(InstitutionalDomains.emailBelongsToDomain("ana@ucm.es", "ucm.es"));
        // Un departamento con subdominio propio sigue perteneciendo a la universidad.
        assertTrue(InstitutionalDomains.emailBelongsToDomain("ana@psi.ucm.es", "ucm.es"));
        // No debe colarse un dominio que solo termina igual.
        assertFalse(InstitutionalDomains.emailBelongsToDomain("ana@noucm.es", "ucm.es"));
        assertFalse(InstitutionalDomains.emailBelongsToDomain("ana@gmail.com", "ucm.es"));
        assertFalse(InstitutionalDomains.emailBelongsToDomain("sin-arroba", "ucm.es"));
        assertFalse(InstitutionalDomains.emailBelongsToDomain(null, "ucm.es"));
        assertFalse(InstitutionalDomains.emailBelongsToDomain("ana@ucm.es", null));
    }
}
