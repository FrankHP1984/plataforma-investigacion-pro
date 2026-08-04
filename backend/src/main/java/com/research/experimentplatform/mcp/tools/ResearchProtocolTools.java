package com.research.experimentplatform.mcp.tools;

import com.research.experimentplatform.mcp.client.PlatformApiException;
import com.research.experimentplatform.mcp.client.PlatformClient;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class ResearchProtocolTools {

    private final PlatformClient platformClient;
    private final ObjectMapper objectMapper;

    public ResearchProtocolTools(PlatformClient platformClient, ObjectMapper objectMapper) {
        this.platformClient = platformClient;
        this.objectMapper = objectMapper;
    }

    @McpTool(name = "consultar_protocolo_versionado",
            description = "Consulta el protocolo de un experimento y todo su historial. DRAFT es editable; "
                    + "FROZEN es la versión vigente e inmutable; SUPERSEDED es una versión histórica sustituida.")
    public JsonNode consultar(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId) {
        try {
            return platformClient.get("/api/experiments/" + experimentId + "/protocol");
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(name = "crear_protocolo",
            description = "Crea el protocolo de un experimento y su versión 1 en DRAFT. Requiere un título "
                    + "y al menos un resumen o contenido JSON estructurado. No declara cumplimiento SPIRIT.")
    public JsonNode crear(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId,
            @McpToolParam(required = true, description = "Título de esta versión del protocolo.") String title,
            @McpToolParam(required = false, description = "Resumen narrativo del protocolo.") String summary,
            @McpToolParam(required = false, description = "Contenido básico como objeto JSON.") JsonNode structuredContent) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("title", title);
            putIfPresent(body, "summary", summary);
            putIfPresent(body, "structuredContent", structuredContent);
            return platformClient.post("/api/experiments/" + experimentId + "/protocol", body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(name = "editar_borrador_protocolo",
            description = "Edita una versión DRAFT. Las versiones FROZEN o SUPERSEDED son inmutables y "
                    + "serán rechazadas. Este reemplazo requiere enviar el contenido completo del borrador.")
    public JsonNode editarBorrador(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId,
            @McpToolParam(required = true, description = "ID de la versión DRAFT.") Long versionId,
            @McpToolParam(required = true, description = "Título completo actualizado.") String title,
            @McpToolParam(required = false, description = "Resumen completo actualizado.") String summary,
            @McpToolParam(required = false, description = "Contenido completo actualizado como objeto JSON.") JsonNode structuredContent) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("title", title);
            putIfPresent(body, "summary", summary);
            putIfPresent(body, "structuredContent", structuredContent);
            return platformClient.put("/api/experiments/" + experimentId + "/protocol/versions/" + versionId, body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(name = "congelar_version_protocolo",
            description = "Congela una versión DRAFT y la vuelve inmutable. Si es una enmienda, sustituye a "
                    + "la versión FROZEN anterior. Es irreversible y solo puede realizarla el investigador "
                    + "principal: confirma explícitamente con el usuario antes de invocarla.")
    public JsonNode congelar(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId,
            @McpToolParam(required = true, description = "ID de la versión DRAFT que se congelará.") Long versionId) {
        try {
            return platformClient.post("/api/experiments/" + experimentId + "/protocol/versions/"
                    + versionId + "/freeze", Map.of());
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(name = "crear_enmienda_protocolo",
            description = "Crea una nueva versión DRAFT basada en la versión FROZEN vigente, sin modificarla. "
                    + "El motivo es obligatorio. Los campos omitidos se copian de la versión base.")
    public JsonNode crearEnmienda(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId,
            @McpToolParam(required = true, description = "ID de la versión FROZEN que sirve de base.") Long baseVersionId,
            @McpToolParam(required = true, description = "Motivo trazable de la enmienda.") String reason,
            @McpToolParam(required = false, description = "Nuevo título; si se omite, se copia el anterior.") String title,
            @McpToolParam(required = false, description = "Nuevo resumen; si se omite, se copia el anterior.") String summary,
            @McpToolParam(required = false, description = "Nuevo contenido JSON; si se omite, se copia el anterior.") JsonNode structuredContent) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("baseVersionId", baseVersionId);
            body.put("reason", reason);
            putIfPresent(body, "title", title);
            putIfPresent(body, "summary", summary);
            putIfPresent(body, "structuredContent", structuredContent);
            return platformClient.post("/api/experiments/" + experimentId + "/protocol/amendments", body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    private void putIfPresent(Map<String, Object> body, String key, Object value) {
        if (value != null) body.put(key, value);
    }

    private JsonNode errorNode(PlatformApiException e) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("error", true);
        node.put("status", e.statusCode());
        node.put("message", e.getMessage());
        return node;
    }
}
