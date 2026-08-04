package com.research.experimentplatform.mcp.auth;

import com.research.experimentplatform.mcp.auth.entity.OAuthToken;
import com.research.experimentplatform.mcp.auth.repository.OAuthTokenRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Protege las llamadas al servidor MCP (/mcp) exigiendo el access_token
 * opaco emitido por TokenController; lo resuelve a la clave pit_... del
 * investigador y la deja disponible para la request actual en
 * CurrentPlatformKeyResolver. Los endpoints del propio flujo OAuth
 * (/authorize, /token, /register, /.well-known/...) no pasan por aqui.
 */
public class McpBearerAuthFilter extends OncePerRequestFilter {

    private final OAuthTokenRepository tokenRepository;
    private final CurrentPlatformKeyResolver keyResolver;
    private final String resourceMetadataUrl;

    public McpBearerAuthFilter(OAuthTokenRepository tokenRepository, CurrentPlatformKeyResolver keyResolver,
                               String resourceMetadataUrl) {
        this.tokenRepository = tokenRepository;
        this.keyResolver = keyResolver;
        this.resourceMetadataUrl = resourceMetadataUrl;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!request.getRequestURI().startsWith("/mcp")) {
            filterChain.doFilter(request, response);
            return;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            unauthorized(response, "Falta el header Authorization: Bearer <access_token>.", false);
            return;
        }
        String accessToken = header.substring("Bearer ".length());
        OAuthToken token = tokenRepository.findById(accessToken).orElse(null);
        if (token == null) {
            unauthorized(response, "access_token invalido.", true);
            return;
        }

        try {
            keyResolver.set(token.getPitKey());
            filterChain.doFilter(request, response);
        } finally {
            keyResolver.clear();
        }
    }

    private void unauthorized(HttpServletResponse response, String message, boolean invalidToken) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String challenge = invalidToken
                ? "Bearer error=\"invalid_token\", resource_metadata=\"" + resourceMetadataUrl + "\""
                : "Bearer resource_metadata=\"" + resourceMetadataUrl + "\"";
        response.setHeader("WWW-Authenticate", challenge);
        response.getWriter().write("{\"error\":\"invalid_token\",\"error_description\":\"" + message + "\"}");
    }
}
