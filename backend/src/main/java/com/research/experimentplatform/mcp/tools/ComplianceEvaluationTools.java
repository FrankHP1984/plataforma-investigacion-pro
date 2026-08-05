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
public class ComplianceEvaluationTools {
    private final PlatformClient client;
    private final ObjectMapper objectMapper;

    public ComplianceEvaluationTools(PlatformClient client, ObjectMapper objectMapper) {
        this.client = client;
        this.objectMapper = objectMapper;
    }

    @McpTool(name = "crear_matriz_evidencia",
            description = "Crea una evaluación versionada de un protocolo FROZEN contra un estándar ACTIVE. "
                    + "La matriz organiza evidencia; no certifica automáticamente el cumplimiento.")
    public JsonNode create(
            @McpToolParam(required = true, description = "ID del experimento") Long experimentId,
            @McpToolParam(required = true, description = "ID de la versión FROZEN del protocolo") Long protocolVersionId,
            @McpToolParam(required = true, description = "ID de la definición ACTIVE del estándar") Long standardDefinitionId) {
        try {
            return client.post(path(experimentId), Map.of("protocolVersionId", protocolVersionId,
                    "standardDefinitionId", standardDefinitionId));
        } catch (PlatformApiException e) { return error(e); }
    }

    @McpTool(name = "consultar_matriz_evidencia",
            description = "Consulta una revisión concreta de la matriz y sus evidencias. No equivale a una certificación.")
    public JsonNode get(
            @McpToolParam(required = true, description = "ID del experimento") Long experimentId,
            @McpToolParam(required = true, description = "ID de la evaluación/revisión") Long evaluationId) {
        try { return client.get(path(experimentId) + "/" + evaluationId); }
        catch (PlatformApiException e) { return error(e); }
    }

    @McpTool(name = "listar_matrices_evidencia",
            description = "Lista el historial de matrices, incluidas revisiones anteriores inmutables.")
    public JsonNode list(@McpToolParam(required = true, description = "ID del experimento") Long experimentId) {
        try { return client.get(path(experimentId)); }
        catch (PlatformApiException e) { return error(e); }
    }

    @McpTool(name = "revisar_item_matriz_evidencia",
            description = "Crea una nueva revisión completa e inmutable al valorar un ítem. "
                    + "Estados: PENDING, COVERED, NOT_APPLICABLE o NOT_EVALUABLE. COVERED exige evidencia; "
                    + "la decisión es evidencia documentada, no certificación automática.")
    public JsonNode revise(
            @McpToolParam(required = true, description = "ID del experimento") Long experimentId,
            @McpToolParam(required = true, description = "ID de la revisión actual") Long evaluationId,
            @McpToolParam(required = true, description = "ID del resultado del ítem en la revisión actual") Long itemResultId,
            @McpToolParam(required = true, description = "PENDING, COVERED, NOT_APPLICABLE o NOT_EVALUABLE") String status,
            @McpToolParam(required = true, description = "AUTO o MANUAL") String applicabilityDecision,
            @McpToolParam(required = false, description = "Justificación obligatoria para decisión MANUAL") String justification,
            @McpToolParam(required = true, description = "Motivo trazable de la nueva revisión") String changeReason,
            @McpToolParam(required = false, description = "URI localizable de evidencia") String evidenceUri,
            @McpToolParam(required = false, description = "Tipo de entidad interna de evidencia") String evidenceEntityType,
            @McpToolParam(required = false, description = "ID de entidad interna de evidencia") String evidenceEntityId,
            @McpToolParam(required = false, description = "Descripción de la evidencia") String evidenceDescription) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("status", status);
            body.put("applicabilityDecision", applicabilityDecision);
            if (justification != null) body.put("applicabilityJustification", justification);
            body.put("changeReason", changeReason);
            if (evidenceUri != null || evidenceEntityType != null || evidenceEntityId != null) {
                Map<String, Object> evidence = new LinkedHashMap<>();
                if (evidenceUri != null) evidence.put("uri", evidenceUri);
                if (evidenceEntityType != null) evidence.put("entityType", evidenceEntityType);
                if (evidenceEntityId != null) evidence.put("entityId", evidenceEntityId);
                if (evidenceDescription != null) evidence.put("description", evidenceDescription);
                body.put("evidence", java.util.List.of(evidence));
            }
            return client.post(path(experimentId) + "/" + evaluationId + "/items/" + itemResultId + "/revisions", body);
        } catch (PlatformApiException e) { return error(e); }
    }

    private static String path(Long experimentId) {
        return "/api/experiments/" + experimentId + "/compliance-evaluations";
    }

    private ObjectNode error(PlatformApiException e) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("error", true); node.put("status", e.statusCode()); node.put("message", e.getMessage());
        return node;
    }
}
