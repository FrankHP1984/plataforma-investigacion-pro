package com.research.experimentplatform.mcp.auth;

import com.research.experimentplatform.mcp.auth.entity.InvestigadorClave;
import com.research.experimentplatform.mcp.auth.repository.InvestigadorClaveRepository;
import com.research.experimentplatform.mcp.config.PlatformProperties;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.Map;

/**
 * Obtiene (y cachea) la clave de acceso personal (pit_...) de un investigador
 * en la plataforma, a partir de un JWT de Supabase ya validado. Solo se
 * llama a POST /api/keys la primera vez que ese investigador hace login por
 * OAuth; las siguientes veces se reutiliza la clave cacheada en
 * InvestigadorClave, evitando acumular claves huerfanas en la plataforma.
 */
@Service
public class PlatformKeyProvisioningService {

    private static final String LABEL = "mcp-oauth-bridge";

    private final RestClient restClient;
    private final InvestigadorClaveRepository claveRepository;

    public PlatformKeyProvisioningService(PlatformProperties platformProperties,
            InvestigadorClaveRepository claveRepository) {
        this.restClient = RestClient.builder().baseUrl(platformProperties.baseUrl()).build();
        this.claveRepository = claveRepository;
    }

    public String obtenerOCrearClave(String supabaseId, String supabaseJwt) {
        return claveRepository.findById(supabaseId)
                .map(InvestigadorClave::getPitKey)
                .orElseGet(() -> crearClave(supabaseId, supabaseJwt));
    }

    private String crearClave(String supabaseId, String supabaseJwt) {
        JsonNode response = restClient.post()
                .uri("/api/keys")
                .header("Authorization", "Bearer " + supabaseJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("label", LABEL))
                .retrieve()
                .body(JsonNode.class);
        String pitKey = response.get("token").asString();
        claveRepository.save(new InvestigadorClave(supabaseId, pitKey));
        return pitKey;
    }
}
