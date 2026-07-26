package com.research.experimentplatform.mcp.auth;

import com.research.experimentplatform.mcp.auth.entity.OAuthCode;
import com.research.experimentplatform.mcp.auth.entity.OAuthToken;
import com.research.experimentplatform.mcp.auth.repository.OAuthCodeRepository;
import com.research.experimentplatform.mcp.auth.repository.OAuthTokenRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

/**
 * Paso 7 del flujo OAuth: intercambia el authorization_code (validando PKCE)
 * por un access_token opaco propio del MCP. Ese access_token es lo unico
 * que el cliente MCP guarda y reenvia; el MCP lo resuelve internamente a la
 * clave pit_... del investigador (ver CurrentPlatformKeyResolver).
 */
@RestController
public class TokenController {

    private final OAuthCodeRepository codeRepository;
    private final OAuthTokenRepository tokenRepository;

    public TokenController(OAuthCodeRepository codeRepository, OAuthTokenRepository tokenRepository) {
        this.codeRepository = codeRepository;
        this.tokenRepository = tokenRepository;
    }

    @PostMapping(value = "/token", consumes = "application/x-www-form-urlencoded")
    public ResponseEntity<Map<String, Object>> token(
            @RequestParam("grant_type") String grantType,
            @RequestParam("code") String code,
            @RequestParam("redirect_uri") String redirectUri,
            @RequestParam("client_id") String clientId,
            @RequestParam("code_verifier") String codeVerifier) {

        if (!"authorization_code".equals(grantType)) {
            return error("unsupported_grant_type", "Solo se soporta authorization_code.");
        }

        OAuthCode oauthCode = codeRepository.findById(code).orElse(null);
        if (oauthCode == null || oauthCode.isUsed()) {
            return error("invalid_grant", "Code invalido o ya usado.");
        }
        if (oauthCode.getExpiresAt().isBefore(Instant.now())) {
            return error("invalid_grant", "Code expirado.");
        }
        if (!oauthCode.getClientId().equals(clientId) || !oauthCode.getRedirectUri().equals(redirectUri)) {
            return error("invalid_grant", "client_id o redirect_uri no coinciden con el code emitido.");
        }
        if (!verificarPkce(oauthCode.getCodeChallenge(), oauthCode.getCodeChallengeMethod(), codeVerifier)) {
            return error("invalid_grant", "code_verifier no coincide con el code_challenge.");
        }

        oauthCode.markUsed();
        codeRepository.save(oauthCode);

        String accessToken = OpaqueTokenGenerator.generate();
        tokenRepository.save(new OAuthToken(accessToken, oauthCode.getSupabaseId(), oauthCode.getPitKey(), clientId));

        return ResponseEntity.ok(Map.of(
                "access_token", accessToken,
                "token_type", "Bearer"
        ));
    }

    private boolean verificarPkce(String codeChallenge, String codeChallengeMethod, String codeVerifier) {
        if (!"S256".equals(codeChallengeMethod)) {
            return false;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            String computed = Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
            return computed.equals(codeChallenge);
        } catch (NoSuchAlgorithmException e) {
            return false;
        }
    }

    private ResponseEntity<Map<String, Object>> error(String error, String description) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", error, "error_description", description));
    }
}
