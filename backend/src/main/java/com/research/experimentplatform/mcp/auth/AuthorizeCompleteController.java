package com.research.experimentplatform.mcp.auth;

import com.research.experimentplatform.mcp.auth.entity.OAuthCode;
import com.research.experimentplatform.mcp.auth.repository.OAuthClientRepository;
import com.research.experimentplatform.mcp.auth.repository.OAuthCodeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Map;

/**
 * Paso 5-6 del flujo OAuth: recibe el JWT de Supabase ya obtenido en el
 * navegador (tras el login del formulario servido por AuthorizeController),
 * lo valida, resuelve/cachea la clave pit_... del investigador, y emite un
 * authorization_code de un solo uso para que el cliente MCP lo cambie por un
 * access_token en /token.
 */
@RestController
public class AuthorizeCompleteController {

    private static final long CODE_TTL_SECONDS = 300;

    private final OAuthClientRepository clientRepository;
    private final OAuthCodeRepository codeRepository;
    private final SupabaseJwtValidator jwtValidator;
    private final PlatformKeyProvisioningService keyProvisioningService;

    public AuthorizeCompleteController(OAuthClientRepository clientRepository,
            OAuthCodeRepository codeRepository,
            SupabaseJwtValidator jwtValidator,
            PlatformKeyProvisioningService keyProvisioningService) {
        this.clientRepository = clientRepository;
        this.codeRepository = codeRepository;
        this.jwtValidator = jwtValidator;
        this.keyProvisioningService = keyProvisioningService;
    }

    @PostMapping("/authorize/complete")
    public ResponseEntity<Map<String, Object>> complete(@RequestBody Map<String, String> body) {
        String jwt = body.get("jwt");
        String clientId = body.get("client_id");
        String redirectUri = body.get("redirect_uri");
        String state = body.getOrDefault("state", "");
        String codeChallenge = body.get("code_challenge");
        String codeChallengeMethod = body.getOrDefault("code_challenge_method", "S256");

        var client = clientRepository.findById(clientId).orElse(null);
        if (client == null || !Arrays.asList(client.getRedirectUris().split(",")).contains(redirectUri)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "invalid_request", "error_description", "Cliente o redirect_uri invalidos."));
        }

        String supabaseId;
        try {
            supabaseId = jwtValidator.validarYObtenerSupabaseId(jwt);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "access_denied", "error_description", e.getMessage()));
        }

        String pitKey = keyProvisioningService.obtenerOCrearClave(supabaseId, jwt);

        String code = OpaqueTokenGenerator.generate();
        codeRepository.save(new OAuthCode(code, clientId, redirectUri, codeChallenge, codeChallengeMethod,
                supabaseId, pitKey, Instant.now().plus(CODE_TTL_SECONDS, ChronoUnit.SECONDS)));

        UriComponentsBuilder redirect = UriComponentsBuilder.fromUriString(redirectUri).queryParam("code", code);
        if (!state.isBlank()) {
            redirect.queryParam("state", state);
        }

        return ResponseEntity.ok(Map.of("redirect_url", redirect.build().toUriString()));
    }
}
