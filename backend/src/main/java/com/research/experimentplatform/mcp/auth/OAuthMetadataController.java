package com.research.experimentplatform.mcp.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Metadata de descubrimiento OAuth 2.1 / MCP Authorization (spec 2025-06-18),
 * para que un cliente MCP (Claude Desktop, claude.ai) descubra los endpoints
 * de autorizacion sin configuracion manual mas alla de la URL base del MCP.
 */
@RestController
public class OAuthMetadataController {

    private final String publicBaseUrl;

    public OAuthMetadataController(@Value("${mcp.public-base-url}") String publicBaseUrl) {
        this.publicBaseUrl = publicBaseUrl;
    }

    @GetMapping("/")
    public Map<String, Object> health() {
        return Map.of("status", "ok", "service", "mcp-investigacion");
    }

    @GetMapping("/.well-known/oauth-authorization-server")
    public Map<String, Object> authorizationServerMetadata() {
        return Map.of(
                "issuer", publicBaseUrl,
                "authorization_endpoint", publicBaseUrl + "/authorize",
                "token_endpoint", publicBaseUrl + "/token",
                "registration_endpoint", publicBaseUrl + "/register",
                "response_types_supported", List.of("code"),
                "grant_types_supported", List.of("authorization_code"),
                "code_challenge_methods_supported", List.of("S256"),
                "token_endpoint_auth_methods_supported", List.of("none")
        );
    }

    @GetMapping({
            "/.well-known/oauth-protected-resource",
            "/.well-known/oauth-protected-resource/mcp"
    })
    public Map<String, Object> protectedResourceMetadata() {
        return Map.of(
                "resource", publicBaseUrl + "/mcp",
                "authorization_servers", List.of(publicBaseUrl)
        );
    }
}
