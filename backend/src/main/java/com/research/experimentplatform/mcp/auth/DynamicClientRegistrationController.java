package com.research.experimentplatform.mcp.auth;

import com.research.experimentplatform.mcp.auth.entity.OAuthClient;
import com.research.experimentplatform.mcp.auth.repository.OAuthClientRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Registro dinamico de clientes OAuth (RFC 7591), requerido por el flujo de
 * autorizacion de MCP: Claude Desktop/claude.ai se registran solos la
 * primera vez que el usuario anade el conector, sin configuracion manual.
 */
@RestController
public class DynamicClientRegistrationController {

    private final OAuthClientRepository clientRepository;

    public DynamicClientRegistrationController(OAuthClientRepository clientRepository) {
        this.clientRepository = clientRepository;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody Map<String, Object> request) {
        @SuppressWarnings("unchecked")
        List<String> redirectUris = (List<String>) request.getOrDefault("redirect_uris", List.of());
        if (redirectUris.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "invalid_client_metadata",
                    "error_description", "redirect_uris es obligatorio"));
        }
        String tokenEndpointAuthMethod = (String) request.getOrDefault("token_endpoint_auth_method", "none");

        String clientId = UUID.randomUUID().toString();
        OAuthClient client = new OAuthClient(clientId, String.join(",", redirectUris), tokenEndpointAuthMethod);
        clientRepository.save(client);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "client_id", clientId,
                "redirect_uris", redirectUris,
                "token_endpoint_auth_method", tokenEndpointAuthMethod,
                "client_id_issued_at", client.getCreatedAt().getEpochSecond()
        ));
    }
}
