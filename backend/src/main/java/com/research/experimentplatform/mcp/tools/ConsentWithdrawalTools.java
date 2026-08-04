package com.research.experimentplatform.mcp.tools;

import com.research.experimentplatform.mcp.client.PlatformApiException;
import com.research.experimentplatform.mcp.client.PlatformClient;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/** Researcher-facing, read-only evidence of participant consent withdrawals. */
@Component
public class ConsentWithdrawalTools {
    private final PlatformClient platformClient;
    private final ObjectMapper objectMapper;

    public ConsentWithdrawalTools(PlatformClient platformClient, ObjectMapper objectMapper) {
        this.platformClient = platformClient;
        this.objectMapper = objectMapper;
    }

    @McpTool(name = "consultar_retiradas_consentimiento",
            description = "Lista las retiradas formales de consentimiento de un experimento accesible al "
                    + "investigador. Incluye la versión aceptada, fecha, motivo y declaración del participante "
                    + "sobre datos previos. Es solo consulta: la retirada únicamente puede realizarla el propio "
                    + "participante. Ninguna declaración implica borrado automático y requiere revisión humana/legal.")
    public JsonNode consultarRetiradasConsentimiento(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId) {
        try {
            return platformClient.get("/api/experiments/" + experimentId
                    + "/documentation/consent/withdrawals");
        } catch (PlatformApiException e) {
            ObjectNode error = objectMapper.createObjectNode();
            error.put("error", true);
            error.put("status", e.statusCode());
            error.put("message", e.getMessage());
            return error;
        }
    }
}
