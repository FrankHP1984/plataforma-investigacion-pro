package com.research.experimentplatform.security;

import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.service.ApiKeyService;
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

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiKeyAuthenticationFilterTest {

    @Mock
    private ApiKeyService apiKeyService;
    @Mock
    private FilterChain filterChain;

    private ApiKeyAuthenticationFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        filter = new ApiKeyAuthenticationFilter(apiKeyService);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void conClaveValida_autenticaComoElUsuarioDueno() throws Exception {
        User dueno = new User("supa-mcp-owner", "owner@test.com", UserRole.RESEARCHER);
        request.addHeader("Authorization", "Bearer pit_tokenvalido");
        when(apiKeyService.authenticateAndTouch("pit_tokenvalido")).thenReturn(Optional.of(dueno));

        filter.doFilterInternal(request, response, filterChain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertEquals("owner@test.com", auth.getName());
        assertEquals("supa-mcp-owner", auth.getDetails());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_RESEARCHER")));
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void conClaveValidaDeCuentaSuspendida_respondeForbiddenYNoContinua() throws Exception {
        User dueno = new User("supa-mcp-owner", "owner@test.com", UserRole.RESEARCHER);
        dueno.setSuspendedAt(java.time.LocalDateTime.now());
        request.addHeader("Authorization", "Bearer pit_tokenvalido");
        when(apiKeyService.authenticateAndTouch("pit_tokenvalido")).thenReturn(Optional.of(dueno));

        filter.doFilterInternal(request, response, filterChain);

        assertEquals(403, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        org.mockito.Mockito.verify(filterChain, org.mockito.Mockito.never()).doFilter(request, response);
    }

    @Test
    void conClaveInvalidaORevocada_noAutentica() throws Exception {
        request.addHeader("Authorization", "Bearer pit_tokenrevocado");
        when(apiKeyService.authenticateAndTouch("pit_tokenrevocado")).thenReturn(Optional.empty());

        filter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void sinCabeceraAuthorization_noAutenticaYContinuaLaCadena() throws Exception {
        filter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void conUnJwtNormalDeSupabase_noIntervieneYDejaPasar() throws Exception {
        // No empieza por "pit_": es responsabilidad de SupabaseAuthenticationFilter, no de este.
        request.addHeader("Authorization", "Bearer eyJhbGciOiJFUzI1NiJ9.something.signature");

        filter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }
}
