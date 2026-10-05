package com.research.experimentplatform.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.service.AdminBootstrapService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.interfaces.ECPublicKey;
import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupabaseAuthenticationFilterTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private FilterChain filterChain;
    @Mock
    private AdminBootstrapService adminBootstrapService;

    private SupabaseAuthenticationFilter filter;
    private ECKey signingKey;       // par de claves "buenas" (la pública se inyecta en el filtro)
    private ECKey otherSigningKey;  // par de claves ajeno, para simular firmas inválidas

    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() throws Exception {
        signingKey = new ECKeyGenerator(Curve.P_256).keyID("test-key").generate();
        otherSigningKey = new ECKeyGenerator(Curve.P_256).keyID("other-key").generate();

        filter = new SupabaseAuthenticationFilter(userRepository, adminBootstrapService);
        ECPublicKey publicKey = signingKey.toECPublicKey();
        // Inyectamos la clave pública directamente para no golpear el JWKS de Supabase por red.
        ReflectionTestUtils.setField(filter, "ecPublicKey", publicKey);

        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private String tokenFirmadoPor(ECKey key, String subject, String email, Date expiration) throws Exception {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder().subject(subject);
        if (email != null) {
            claims.claim("email", email);
        }
        if (expiration != null) {
            claims.expirationTime(expiration);
        }
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(key.getKeyID()).build(),
                claims.build());
        jwt.sign(new ECDSASigner(key));
        return jwt.serialize();
    }

    private Date enUnaHora() {
        return new Date(System.currentTimeMillis() + 3_600_000);
    }

    private Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    // --- Cuenta suspendida y primer ADMIN ---

    @Test
    void cuentaSuspendida_respondeForbiddenConCodigoYNoContinuaLaCadena() throws Exception {
        User user = new User("supa-123", "suspendida@test.com", UserRole.RESEARCHER);
        user.setSuspendedAt(java.time.LocalDateTime.now());
        when(userRepository.findBySupabaseId("supa-123")).thenReturn(Optional.of(user));

        request.addHeader("Authorization", "Bearer " + tokenFirmadoPor(signingKey, "supa-123", "suspendida@test.com", enUnaHora()));
        filter.doFilterInternal(request, response, filterChain);

        assertEquals(403, response.getStatus());
        assertTrue(response.getContentAsString().contains("ACCOUNT_SUSPENDED"));
        assertNull(authentication());
        verify(filterChain, org.mockito.Mockito.never()).doFilter(request, response);
    }

    @Test
    void correoConfirmadoEnUserMetadata_sePasaComoVerificadoAlArranqueDeAdmin() throws Exception {
        User user = new User("supa-123", "creador@epistelaris.test", UserRole.RESEARCHER);
        when(userRepository.findBySupabaseId("supa-123")).thenReturn(Optional.of(user));
        JWTClaimsSet claims = new JWTClaimsSet.Builder().subject("supa-123")
                .claim("email", "creador@epistelaris.test")
                .claim("user_metadata", java.util.Map.of("email_verified", true))
                .expirationTime(enUnaHora()).build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.ES256).keyID("test-key").build(), claims);
        jwt.sign(new ECDSASigner(signingKey));

        request.addHeader("Authorization", "Bearer " + jwt.serialize());
        filter.doFilterInternal(request, response, filterChain);

        verify(adminBootstrapService).promoteIfListed(user, true);
    }

    @Test
    void correoSinConfirmar_sePasaComoNoVerificadoAlArranqueDeAdmin() throws Exception {
        User user = new User("supa-123", "creador@epistelaris.test", UserRole.RESEARCHER);
        when(userRepository.findBySupabaseId("supa-123")).thenReturn(Optional.of(user));

        request.addHeader("Authorization", "Bearer " + tokenFirmadoPor(signingKey, "supa-123", "creador@epistelaris.test", enUnaHora()));
        filter.doFilterInternal(request, response, filterChain);

        verify(adminBootstrapService).promoteIfListed(user, false);
    }

    // --- Token válido ---

    @Test
    void tokenValidoDeUsuarioConocido_estableceAutenticacionConSuRol() throws Exception {
        User user = new User("supa-123", "investigador@test.com", UserRole.RESEARCHER);
        when(userRepository.findBySupabaseId("supa-123")).thenReturn(Optional.of(user));

        String token = tokenFirmadoPor(signingKey, "supa-123", "investigador@test.com", enUnaHora());
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilterInternal(request, response, filterChain);

        Authentication auth = authentication();
        assertNotNull(auth);
        assertEquals("investigador@test.com", auth.getPrincipal());
        assertEquals("supa-123", auth.getDetails());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_RESEARCHER")));
        verify(filterChain, times(1)).doFilter(request, response);
    }

    @Test
    void tokenValidoDeUsuarioDesconocido_usaRolAuthenticatedPorDefecto() throws Exception {
        when(userRepository.findBySupabaseId("supa-nuevo")).thenReturn(Optional.empty());

        String token = tokenFirmadoPor(signingKey, "supa-nuevo", "nuevo@test.com", enUnaHora());
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilterInternal(request, response, filterChain);

        Authentication auth = authentication();
        assertNotNull(auth);
        assertEquals("supa-nuevo", auth.getDetails());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_AUTHENTICATED")));
        verify(filterChain, times(1)).doFilter(request, response);
    }

    @Test
    void tokenValidoSinEmail_usaElSupabaseIdComoPrincipal() throws Exception {
        User user = new User("supa-123", "investigador@test.com", UserRole.RESEARCHER);
        when(userRepository.findBySupabaseId("supa-123")).thenReturn(Optional.of(user));

        String token = tokenFirmadoPor(signingKey, "supa-123", null, enUnaHora());
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilterInternal(request, response, filterChain);

        assertEquals("supa-123", authentication().getPrincipal());
    }

    // --- Tokens rechazados (la cadena continúa, pero sin autenticación) ---

    @Test
    void tokenExpirado_noAutenticaPeroContinuaLaCadena() throws Exception {
        Date hace_una_hora = new Date(System.currentTimeMillis() - 3_600_000);
        String token = tokenFirmadoPor(signingKey, "supa-123", "investigador@test.com", hace_una_hora);
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilterInternal(request, response, filterChain);

        assertNull(authentication());
        verify(filterChain, times(1)).doFilter(request, response);
    }

    @Test
    void firmaInvalida_noAutenticaPeroContinuaLaCadena() throws Exception {
        // Firmado con una clave distinta de la que tiene el filtro: la verificación debe fallar.
        String token = tokenFirmadoPor(otherSigningKey, "supa-123", "investigador@test.com", enUnaHora());
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilterInternal(request, response, filterChain);

        assertNull(authentication());
        verify(filterChain, times(1)).doFilter(request, response);
    }

    @Test
    void tokenMalformado_noAutenticaPeroContinuaLaCadena() throws Exception {
        request.addHeader("Authorization", "Bearer esto-no-es-un-jwt");

        filter.doFilterInternal(request, response, filterChain);

        assertNull(authentication());
        verify(filterChain, times(1)).doFilter(request, response);
    }

    @Test
    void sinCabeceraAuthorization_noAutenticaPeroContinuaLaCadena() throws Exception {
        filter.doFilterInternal(request, response, filterChain);

        assertNull(authentication());
        verify(filterChain, times(1)).doFilter(request, response);
    }

    @Test
    void cabeceraSinPrefijoBearer_seIgnora() throws Exception {
        request.addHeader("Authorization", "Basic dXNlcjpwYXNz");

        filter.doFilterInternal(request, response, filterChain);

        assertNull(authentication());
        verify(filterChain, times(1)).doFilter(request, response);
    }

    // --- Servicio de autenticación degradado (clave no disponible) ---

    @Test
    void claveNoDisponibleEnCooldown_dejaPasarSinAutenticarYSinGolpearLaRed() throws Exception {
        // Sin clave pública y con el cooldown activo: loadEcPublicKeyIfNeeded no debe intentar
        // recargar el JWKS (no hay URL configurada, una recarga fallaría/colgaría).
        ReflectionTestUtils.setField(filter, "ecPublicKey", null);
        ReflectionTestUtils.setField(filter, "nextRetryAtMillis", Long.MAX_VALUE);
        lenient().when(userRepository.findBySupabaseId(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(Optional.empty());

        String token = tokenFirmadoPor(signingKey, "supa-123", "investigador@test.com", enUnaHora());
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilterInternal(request, response, filterChain);

        assertNull(authentication());
        verify(filterChain, times(1)).doFilter(request, response);
    }
}
