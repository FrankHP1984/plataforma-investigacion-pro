package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.ApiKeyDTO;
import com.research.experimentplatform.dto.CreateApiKeyRequest;
import com.research.experimentplatform.dto.CreateApiKeyResponse;
import com.research.experimentplatform.service.ApiKeyService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/keys")
@Tag(name = "Claves de acceso", description = "Claves de acceso personales para autenticación externa (p. ej. un servidor MCP)")
public class ApiKeyController {

    private final ApiKeyService apiKeyService;

    public ApiKeyController(ApiKeyService apiKeyService) {
        this.apiKeyService = apiKeyService;
    }

    @PostMapping
    public ResponseEntity<CreateApiKeyResponse> createApiKey(
            @Valid @RequestBody CreateApiKeyRequest request,
            Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        CreateApiKeyResponse response = apiKeyService.createApiKey(supabaseId, request.getLabel());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<ApiKeyDTO>> listApiKeys(Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(apiKeyService.listApiKeys(supabaseId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> revokeApiKey(@PathVariable Long id, Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        apiKeyService.revokeApiKey(id, supabaseId);
        return ResponseEntity.noContent().build();
    }
}
