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

/** Tools for recording external ethics-review evidence. They never grant ethical approval. */
@Component
public class EthicsReviewTools {
    private final PlatformClient platformClient;
    private final ObjectMapper objectMapper;

    public EthicsReviewTools(PlatformClient platformClient, ObjectMapper objectMapper) {
        this.platformClient = platformClient;
        this.objectMapper = objectMapper;
    }

    @McpTool(name = "consultar_revision_etica",
            description = "Consulta el historial inmutable de evidencia de revisión ética externa de un experimento. "
                    + "Epistelaris muestra lo registrado, pero no concede ni certifica aprobación ética.")
    public JsonNode consultarRevisionEtica(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId) {
        try {
            return platformClient.get("/api/experiments/" + experimentId + "/ethics-reviews");
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(name = "registrar_revision_etica",
            description = "Añade una entrada inmutable de evidencia sobre una revisión ética externa. "
                    + "PENDING puede registrarlo un investigador con edición. APPROVED, APPROVED_WITH_CONDITIONS, "
                    + "REJECTED, EXPIRED y NOT_REQUIRED_JUSTIFIED solo puede declararlos el investigador principal. "
                    + "Las decisiones deben vincularse a la versión FROZEN del protocolo que cubren; "
                    + "La herramienta no solicita una revisión ni concede aprobación: documenta una decisión externa.")
    public JsonNode registrarRevisionEtica(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId,
            @McpToolParam(required = false, description = "ID de la versión FROZEN del protocolo. Opcional solo para PENDING; obligatorio para decisiones.") Long protocolVersionId,
            @McpToolParam(required = true, description = "Estado exacto: NOT_REQUIRED_JUSTIFIED, PENDING, APPROVED, APPROVED_WITH_CONDITIONS, REJECTED o EXPIRED.") String status,
            @McpToolParam(required = false, description = "Organismo o comité revisor. Obligatorio salvo NOT_REQUIRED_JUSTIFIED.") String reviewBody,
            @McpToolParam(required = false, description = "Referencia externa de la decisión. Obligatoria para una decisión final.") String externalReference,
            @McpToolParam(required = false, description = "Fecha de envío ISO YYYY-MM-DD; obligatoria en PENDING.") String submittedOn,
            @McpToolParam(required = false, description = "Fecha de decisión ISO YYYY-MM-DD; obligatoria en estados decididos.") String decisionOn,
            @McpToolParam(required = false, description = "Fecha de caducidad ISO YYYY-MM-DD.") String expiresOn,
            @McpToolParam(required = false, description = "Número de versión del consentimiento que la decisión externa aprobó, si procede.") Integer approvedConsentVersionNumber,
            @McpToolParam(required = false, description = "Justificación; obligatoria para NOT_REQUIRED_JUSTIFIED.") String justification,
            @McpToolParam(required = false, description = "Condiciones u otras notas.") String notes,
            @McpToolParam(required = false, description = "URI o referencia al documento probatorio; no sube archivos. Obligatoria para decisiones externas.") String evidenceReference) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("status", status);
            if (protocolVersionId != null) body.put("protocolVersionId", protocolVersionId);
            put(body, "reviewBody", reviewBody);
            put(body, "externalReference", externalReference);
            put(body, "submittedOn", submittedOn);
            put(body, "decisionOn", decisionOn);
            put(body, "expiresOn", expiresOn);
            if (approvedConsentVersionNumber != null) body.put("approvedConsentVersionNumber", approvedConsentVersionNumber);
            put(body, "justification", justification);
            put(body, "notes", notes);
            put(body, "evidenceReference", evidenceReference);
            return platformClient.post("/api/experiments/" + experimentId + "/ethics-reviews", body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    private static void put(Map<String, Object> body, String key, String value) {
        if (value != null && !value.isBlank()) body.put(key, value.trim());
    }

    private ObjectNode errorNode(PlatformApiException e) {
        ObjectNode error = objectMapper.createObjectNode();
        error.put("error", true);
        error.put("status", e.statusCode());
        error.put("message", e.getMessage());
        return error;
    }
}
