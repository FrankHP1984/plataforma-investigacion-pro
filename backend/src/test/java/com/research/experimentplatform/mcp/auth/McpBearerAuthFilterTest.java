package com.research.experimentplatform.mcp.auth;

import com.research.experimentplatform.mcp.auth.repository.OAuthTokenRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class McpBearerAuthFilterTest {
    private static final String METADATA =
            "https://plataforma-investigacion-pro.onrender.com/.well-known/oauth-protected-resource";

    @Test
    void missingBearerTokenReturnsDiscoverableOAuthChallenge() throws Exception {
        OAuthTokenRepository tokens = mock(OAuthTokenRepository.class);
        McpBearerAuthFilter filter = new McpBearerAuthFilter(tokens, mock(CurrentPlatformKeyResolver.class), METADATA);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertEquals("Bearer resource_metadata=\"" + METADATA + "\"",
                response.getHeader("WWW-Authenticate"));
        assertTrue(response.getContentType().contains("application/json"));
        assertEquals("UTF-8", response.getCharacterEncoding());
    }

    @Test
    void unknownBearerTokenReportsInvalidTokenAndMetadata() throws Exception {
        OAuthTokenRepository tokens = mock(OAuthTokenRepository.class);
        when(tokens.findById("unknown")).thenReturn(Optional.empty());
        McpBearerAuthFilter filter = new McpBearerAuthFilter(tokens, mock(CurrentPlatformKeyResolver.class), METADATA);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
        request.addHeader("Authorization", "Bearer unknown");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertEquals("Bearer error=\"invalid_token\", resource_metadata=\"" + METADATA + "\"",
                response.getHeader("WWW-Authenticate"));
    }
}
