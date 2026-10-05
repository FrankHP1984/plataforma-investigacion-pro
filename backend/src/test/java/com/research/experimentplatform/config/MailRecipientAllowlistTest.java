package com.research.experimentplatform.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MailRecipientAllowlistTest {

    @Test
    void enProduccion_noSeFiltraNada() {
        MailRecipientAllowlist lista = new MailRecipientAllowlist(AppEnvironment.Name.PRODUCTION, "");
        assertFalse(lista.isActive());
        assertTrue(lista.allows("cualquiera@gmail.com"));
    }

    @Test
    void enStagingSinLista_noSaleNingunCorreo() {
        MailRecipientAllowlist lista = new MailRecipientAllowlist(AppEnvironment.Name.STAGING, " ");
        assertTrue(lista.isActive());
        assertFalse(lista.allows("cualquiera@gmail.com"));
    }

    @Test
    void enStaging_aceptaCorreosExactosYDominiosConSusSubdominios() {
        MailRecipientAllowlist lista = new MailRecipientAllowlist(AppEnvironment.Name.STAGING,
                "@pruebas.ejemplo.com, Ana@Correo.com");
        assertTrue(lista.allows("maria.lopez.7f3a@pruebas.ejemplo.com"));
        assertTrue(lista.allows("x@qa.pruebas.ejemplo.com"));
        assertTrue(lista.allows("Ana Ruiz <ana@correo.com>"));
        assertFalse(lista.allows("x@malpruebas.ejemplo.com"));
        assertFalse(lista.allows("otra@correo.com"));
        assertFalse(lista.allows("sin-arroba"));
    }

    @Test
    void enLocal_soloFiltraSiHayLista() {
        assertFalse(new MailRecipientAllowlist(AppEnvironment.Name.LOCAL, "").isActive());
        assertTrue(new MailRecipientAllowlist(AppEnvironment.Name.LOCAL, "@x.com").isActive());
    }
}
