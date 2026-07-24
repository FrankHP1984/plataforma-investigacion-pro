package com.research.experimentplatform.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigTest {

    private CorsConfiguration corsConfiguration;

    @BeforeEach
    void setUp() {
        // El filtro de autenticación no lo usa corsConfigurationSource(), no hace falta uno real.
        SecurityConfig securityConfig = new SecurityConfig(null, null);
        ReflectionTestUtils.setField(securityConfig, "allowedOrigins",
                "http://localhost:3000,http://localhost:5173");

        CorsConfigurationSource source = securityConfig.corsConfigurationSource();
        corsConfiguration = source.getCorsConfiguration(new MockHttpServletRequest());
    }

    // --- Orígenes ---

    @Test
    void origenesPermitidos_seLeenDeLaPropiedadCorsAllowedOrigins() {
        assertEquals(List.of("http://localhost:3000", "http://localhost:5173"),
                corsConfiguration.getAllowedOrigins());
    }

    @Test
    void checkOrigin_origenPermitido_seAcepta() {
        assertNotNull(corsConfiguration.checkOrigin("http://localhost:5173"));
    }

    @Test
    void checkOrigin_origenNoPermitido_seRechaza() {
        assertNull(corsConfiguration.checkOrigin("https://evil.example.com"));
    }

    // --- Métodos ---

    @Test
    void metodosPermitidos_incluyenLosVerbosCrudUsadosPorLaApi() {
        assertEquals(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"),
                corsConfiguration.getAllowedMethods());
    }

    @Test
    void checkHttpMethod_metodoPermitido_seAcepta() {
        assertNotNull(corsConfiguration.checkHttpMethod(HttpMethod.PATCH));
    }

    @Test
    void checkHttpMethod_metodoNoPermitido_seRechaza() {
        assertNull(corsConfiguration.checkHttpMethod(HttpMethod.TRACE));
    }

    // --- Cabeceras: el punto que motivó este test (antes era "*") ---

    @Test
    void cabecerasPermitidas_esUnaListaExplicitaNoComodin() {
        assertEquals(List.of("Authorization", "Content-Type", "Accept"),
                corsConfiguration.getAllowedHeaders());
        assertTrue(!corsConfiguration.getAllowedHeaders().contains("*"));
    }

    @Test
    void checkHeaders_authorization_sePermite() {
        assertNotNull(corsConfiguration.checkHeaders(List.of("Authorization")));
    }

    @Test
    void checkHeaders_contentType_sePermite() {
        assertNotNull(corsConfiguration.checkHeaders(List.of("Content-Type")));
    }

    @Test
    void checkHeaders_accept_sePermite() {
        assertNotNull(corsConfiguration.checkHeaders(List.of("Accept")));
    }

    @Test
    void checkHeaders_combinacionDeLasTresPermitidas_sePermite() {
        assertNotNull(corsConfiguration.checkHeaders(List.of("Authorization", "Content-Type", "Accept")));
    }

    @Test
    void checkHeaders_cabeceraNoListada_seRechaza() {
        assertNull(corsConfiguration.checkHeaders(List.of("X-Custom-Header")));
    }

    @Test
    void checkHeaders_cabeceraSensibleNoListada_seRechaza() {
        // Cabeceras que un atacante podría intentar forzar vía CORS si la lista fuera demasiado amplia.
        assertNull(corsConfiguration.checkHeaders(List.of("X-Forwarded-For")));
        assertNull(corsConfiguration.checkHeaders(List.of("X-Api-Key")));
    }

    @Test
    void checkHeaders_unaPermitidaYOtraNoListada_soloDevuelveLaPermitida() {
        // Spring no rechaza el preflight entero: devuelve el subconjunto permitido. Es el navegador
        // el que, al no encontrar "X-Custom-Header" en la respuesta, bloqueará esa cabecera concreta.
        assertEquals(List.of("Authorization"),
                corsConfiguration.checkHeaders(List.of("Authorization", "X-Custom-Header")));
    }

    // --- Credenciales y cache de preflight ---

    @Test
    void allowCredentials_esTrue() {
        assertTrue(corsConfiguration.getAllowCredentials());
    }

    @Test
    void maxAge_esUnaHora() {
        assertEquals(3600L, corsConfiguration.getMaxAge());
    }
}
