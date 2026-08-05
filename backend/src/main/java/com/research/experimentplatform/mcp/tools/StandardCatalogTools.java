package com.research.experimentplatform.mcp.tools;

import com.research.experimentplatform.mcp.client.PlatformApiException;
import com.research.experimentplatform.mcp.client.PlatformClient;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@Component
public class StandardCatalogTools {
    private final PlatformClient platformClient;
    private final ObjectMapper objectMapper;

    public StandardCatalogTools(PlatformClient platformClient, ObjectMapper objectMapper) {
        this.platformClient = platformClient;
        this.objectMapper = objectMapper;
    }

    @McpTool(name = "listar_estandares_metodologicos",
            description = "Lista el catálogo versionado de estándares metodológicos. Por defecto devuelve "
                    + "solo versiones activas y revisadas. El catálogo orienta la evaluación de evidencia; no certifica cumplimiento.")
    public JsonNode listar(
            @McpToolParam(required = false,
                    description = "Si es true, incluye borradores y versiones sustituidas. Por defecto false.") Boolean incluirInactivos) {
        try {
            boolean activeOnly = !Boolean.TRUE.equals(incluirInactivos);
            return platformClient.get("/api/standards?activeOnly=" + activeOnly);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(name = "consultar_items_estandar",
            description = "Consulta, en orden oficial, los resúmenes propios y expectativas de evidencia de un estándar. "
                    + "Cada resultado enlaza la fuente primaria y distingue la severidad interna de priorización.")
    public JsonNode consultarItems(
            @McpToolParam(required = true, description = "ID de la definición versionada del estándar.") Long standardId) {
        try {
            return platformClient.get("/api/standards/" + standardId + "/items");
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(name = "consultar_item_estandar",
            description = "Consulta un ítem concreto del catálogo mediante su código estable, por ejemplo 21 o 24a.")
    public JsonNode consultarItem(
            @McpToolParam(required = true, description = "ID de la definición versionada del estándar.") Long standardId,
            @McpToolParam(required = true, description = "Código estable del ítem dentro del estándar.") String itemCode) {
        try {
            return platformClient.get("/api/standards/" + standardId + "/items/" + itemCode);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    private JsonNode errorNode(PlatformApiException e) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("error", true);
        node.put("status", e.statusCode());
        node.put("message", e.getMessage());
        return node;
    }
}
