package com.research.experimentplatform.mcp.tools;

import com.research.experimentplatform.mcp.client.PlatformApiException;
import com.research.experimentplatform.mcp.client.PlatformClient;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Herramientas MCP de solo lectura sobre la Plataforma de Investigacion. Cada metodo
 * anotado con @McpTool queda expuesto al modelo (Claude Desktop u otro cliente MCP) con
 * su nombre y descripcion como unica documentacion disponible para decidir cuando usarlo:
 * por eso las descripciones son explicitas sobre que devuelven y cuando conviene llamarlas.
 *
 * Ninguna de estas herramientas crea, modifica ni elimina datos en la plataforma.
 */
@Component
public class InvestigationTools {

    private final PlatformClient platformClient;
    private final ObjectMapper objectMapper;

    public InvestigationTools(PlatformClient platformClient, ObjectMapper objectMapper) {
        this.platformClient = platformClient;
        this.objectMapper = objectMapper;
    }

    @McpTool(
            name = "listar_experimentos",
            description = "Lista los experimentos del investigador autenticado (dueno de la clave de "
                    + "acceso), tal como los devuelve la plataforma en /api/experiments/my. Usa esta "
                    + "herramienta cuando el usuario pida ver 'mis experimentos', busque un experimento "
                    + "por nombre entre los suyos, o necesite los IDs de sus experimentos antes de "
                    + "consultar detalles, respuestas o estadisticas de uno en concreto."
    )
    public JsonNode listarExperimentos() {
        try {
            return platformClient.get("/api/experiments/my");
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "consultar_experimento",
            description = "Obtiene la vista completa de un experimento por su ID: sus datos generales "
                    + "(titulo, descripcion, tipo de diseno, fechas, estado), la lista de sus grupos "
                    + "experimentales y la lista de sus fases. Combina tres llamadas a la plataforma "
                    + "(/api/experiments/{id}, /{id}/groups, /{id}/phases) en un unico resultado. Usa "
                    + "esta herramienta cuando el usuario pregunte por el diseno, la configuracion, el "
                    + "estado o la estructura (grupos/fases) de un experimento especifico."
    )
    public JsonNode consultarExperimento(
            @McpToolParam(required = true, description = "ID numerico del experimento, obtenido por "
                    + "ejemplo con listar_experimentos.")
            Long id
    ) {
        try {
            JsonNode experimento = platformClient.get("/api/experiments/" + id);
            JsonNode grupos = platformClient.get("/api/experiments/" + id + "/groups");
            JsonNode fases = platformClient.get("/api/experiments/" + id + "/phases");

            ObjectNode resultado = objectMapper.createObjectNode();
            resultado.set("experimento", experimento);
            resultado.set("grupos", grupos);
            resultado.set("fases", fases);
            return resultado;
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "consultar_respuestas",
            description = "Obtiene todas las respuestas registradas por los participantes de un "
                    + "experimento (/api/experiments/{id}/responses): que pregunta respondieron, en que "
                    + "fase/grupo y con que valor. Usa esta herramienta cuando el usuario quiera revisar, "
                    + "resumir o analizar los datos crudos recolectados en un experimento, no solo su "
                    + "configuracion."
    )
    public JsonNode consultarRespuestas(
            @McpToolParam(required = true, description = "ID numerico del experimento cuyas respuestas "
                    + "se quieren consultar.")
            Long experimentoId
    ) {
        try {
            return platformClient.get("/api/experiments/" + experimentoId + "/responses");
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "consultar_estadisticas",
            description = "Obtiene las estadisticas agregadas de un experimento (/api/experiments/{id}/stats): "
                    + "cifras globales (total de inscritos, activos, completados y tasa de finalizacion), "
                    + "estadisticas por grupo (inscritos, completados y tasa de finalizacion por cada grupo; "
                    + "esta lista viene vacia si el diseno no usa grupos entre sujetos; BETWEEN_SUBJECTS, "
                    + "MIXED_SUBJECTS y FACTORIAL_2X2 si tienen grupos comparables), y estadisticas por fase (numero de "
                    + "preguntas, respuestas recibidas, tasa de respuesta, y un tiempo medio de finalizacion de "
                    + "fase por participante). Ese tiempo medio es una APROXIMACION calculada como el promedio, "
                    + "entre inscripciones, de (marca de tiempo de la ultima respuesta menos la de la primera) "
                    + "dentro de esa fase: no es una medicion exacta de cuanto reflexiono cada participante, y "
                    + "puede resultar enganosamente bajo si alguien respondio una sola pregunta de la fase. "
                    + "Usa esta herramienta cuando el usuario pida un resumen numerico, progreso, tasas de "
                    + "finalizacion o de respuesta, o comparaciones entre grupos/fases de un experimento, en "
                    + "vez de las respuestas individuales crudas (para eso usa consultar_respuestas)."
    )
    public JsonNode consultarEstadisticas(
            @McpToolParam(required = true, description = "ID numerico del experimento cuyas estadisticas "
                    + "se quieren consultar.")
            Long experimentoId
    ) {
        try {
            return platformClient.get("/api/experiments/" + experimentoId + "/stats");
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "consultar_preguntas_fase",
            description = "Lista las preguntas configuradas en una fase (/api/questions/phases/{phaseId}): "
                    + "texto, tipo (TEXT, NUMBER, SCALE, MULTIPLE_CHOICE o BOOLEAN), opciones (si aplica), "
                    + "rango minimo/maximo (si aplica), si es obligatoria, su orden y si es una pregunta de "
                    + "control de atencion. Usa esta herramienta antes de agregar_pregunta o editar_pregunta, "
                    + "para ver que preguntas ya existen en esa fase y que orden (questionOrder) usar a "
                    + "continuacion; o cuando el usuario pregunte que preguntas tiene configurada una fase."
    )
    public JsonNode consultarPreguntasFase(
            @McpToolParam(required = true, description = "ID numerico de la fase cuyas preguntas se "
                    + "quieren listar.")
            Long phaseId
    ) {
        try {
            return platformClient.get("/api/questions/phases/" + phaseId);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "consultar_respuestas_pregunta",
            description = "Obtiene solo las respuestas recibidas para UNA pregunta puntual "
                    + "(/api/questions/{questionId}/responses), en vez de todas las respuestas del "
                    + "experimento completo. Usa esta herramienta cuando el usuario quiera analizar o "
                    + "resumir como respondieron los participantes a una pregunta especifica (por ejemplo "
                    + "una pregunta de control de atencion, o una pregunta de escala en particular), en "
                    + "vez de consultar_respuestas que trae todo el experimento junto."
    )
    public JsonNode consultarRespuestasPregunta(
            @McpToolParam(required = true, description = "ID numerico de la pregunta cuyas respuestas se "
                    + "quieren consultar.")
            Long questionId
    ) {
        try {
            return platformClient.get("/api/questions/" + questionId + "/responses");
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
