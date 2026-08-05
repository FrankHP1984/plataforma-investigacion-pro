package com.research.experimentplatform.mcp.tools;

import com.research.experimentplatform.mcp.client.PlatformApiException;
import com.research.experimentplatform.mcp.client.PlatformClient;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Herramientas MCP de ESCRITURA para crear y configurar experimentos en la Plataforma de
 * Investigacion. A diferencia de las herramientas de {@link InvestigationTools}, estas
 * modifican datos reales. No incluye borrado: eliminar experimentos/grupos/fases/preguntas
 * es deliberadamente manual, solo desde la plataforma (ver README).
 *
 * El flujo esperado es: crear_experimento (queda en DRAFT) -> agregar_grupo / agregar_fase
 * segun el tipo de diseno -> crear_pregunta en cada fase (obligatorio: una fase sin ninguna
 * pregunta no puede activarse) -> activar_experimento (valida la estructura completa y la
 * deja lista para participantes) -> ... recoleccion de datos ... -> finalizar_experimento.
 * La estructura (grupos, fases, tipo de diseno) solo se puede modificar mientras el
 * experimento sigue en DRAFT: una vez activado, ya no. Las herramientas editar_* permiten
 * corregir lo ya creado mientras sigue en DRAFT.
 *
 * activar_experimento y finalizar_experimento son transiciones de estado irreversibles
 * (no se puede volver de ACTIVE a DRAFT, ni de FINISHED a ACTIVE): sus descripciones exigen
 * explicitamente confirmar con el usuario antes de llamarlas.
 *
 * La creacion del experimento, de sus grupos y de sus fases casi no valida reglas de diseno
 * por si sola (solo campos obligatorios basicos); toda la validacion fuerte de "esta es una
 * estructura valida para este tipo de diseno" ocurre al llamar activar_experimento. Por eso
 * conviene consultar el recurso MCP guia_disenos_experimentales antes de decidir el
 * designType y la cantidad de grupos/fases/preguntas a crear.
 */
@Component
public class ExperimentManagementTools {

    private final PlatformClient platformClient;
    private final ObjectMapper objectMapper;

    public ExperimentManagementTools(PlatformClient platformClient, ObjectMapper objectMapper) {
        this.platformClient = platformClient;
        this.objectMapper = objectMapper;
    }

    @McpTool(
            name = "crear_experimento",
            description = "Crea un experimento nuevo en estado DRAFT (borrador): POST /api/experiments. "
                    + "Solo crea el experimento base (titulo, estrategia operativa de diseno, fechas, textos de "
                    + "consentimiento/debriefing); todavia no tiene grupos ni fases. Despues hay que "
                    + "llamar a agregar_grupo y/o agregar_fase segun el tipo de diseno elegido, luego "
                    + "crear_pregunta en cada fase, y opcionalmente a activar_experimento cuando este "
                    + "listo. Antes de llamar a esta herramienta, consulta guia_protocolo_investigacion "
                    + "y guia_disenos_experimentales, separa el protocolo externo de los campos que "
                    + "Epistelaris puede guardar, comunica los pendientes metodologicos y confirma con "
                    + "el usuario el plan y el diseno elegidos."
    )
    public JsonNode crearExperimento(
            @McpToolParam(required = true, description = "Titulo del experimento (maximo 255 caracteres).")
            String title,
            @McpToolParam(required = true, description = "Estrategia operativa principal. Debe ser exactamente "
                    + "uno de: PRETEST_POSTTEST, BETWEEN_SUBJECTS, WITHIN_SUBJECTS, MIXED_SUBJECTS, FACTORIAL, LONGITUDINAL, "
                    + "CROSS_SECTIONAL. Si hay brazos asignados, usa BETWEEN_SUBJECTS aunque el protocolo "
                    + "tambien tenga pretest, postest o seguimientos mediante fases. Consulta el recurso "
                    + "guia_disenos_experimentales si no estas seguro de cual corresponde.")
            String designType,
            @McpToolParam(required = false, description = "Descripcion del experimento (maximo 2000 "
                    + "caracteres). Opcional.")
            String description,
            @McpToolParam(required = false, description = "Fecha/hora de inicio en formato ISO-8601 "
                    + "(ejemplo: 2026-08-01T09:00:00). Opcional, pero si se indica no puede estar en el "
                    + "pasado.")
            String startDate,
            @McpToolParam(required = false, description = "Fecha/hora de fin en formato ISO-8601. "
                    + "Opcional, pero si se indica junto con startDate debe ser posterior a esa fecha.")
            String endDate,
            @McpToolParam(required = false, description = "Texto de consentimiento informado que veran "
                    + "los participantes (maximo 5000 caracteres). Opcional.")
            String consentText,
            @McpToolParam(required = false, description = "Texto de debriefing mostrado a los "
                    + "participantes al terminar (maximo 5000 caracteres). Opcional.")
            String debriefingText
    ) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("title", title);
            body.put("designType", designType);
            putIfPresent(body, "description", description);
            putIfPresent(body, "startDate", startDate);
            putIfPresent(body, "endDate", endDate);
            putIfPresent(body, "consentText", consentText);
            putIfPresent(body, "debriefingText", debriefingText);
            return platformClient.post("/api/experiments", body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "editar_experimento",
            description = "Edita campos del experimento base: PUT /api/experiments/{id}. Es una "
                    + "actualizacion parcial (tipo PATCH): solo se envian los campos que se quieren "
                    + "cambiar, el resto se deja igual. Cambiar designType solo funciona si el "
                    + "experimento sigue en DRAFT. No se puede usar esta herramienta para cambiar el "
                    + "estado (DRAFT/ACTIVE/FINISHED): para eso usa activar_experimento o "
                    + "finalizar_experimento."
    )
    public JsonNode editarExperimento(
            @McpToolParam(required = true, description = "ID del experimento a editar.")
            Long experimentId,
            @McpToolParam(required = false, description = "Nuevo titulo (maximo 255 caracteres). Omitir "
                    + "si no se quiere cambiar.")
            String title,
            @McpToolParam(required = false, description = "Nueva descripcion (maximo 2000 caracteres). "
                    + "Omitir si no se quiere cambiar.")
            String description,
            @McpToolParam(required = false, description = "Nueva estrategia operativa de diseno (PRETEST_POSTTEST, "
                    + "BETWEEN_SUBJECTS, WITHIN_SUBJECTS, MIXED_SUBJECTS, FACTORIAL, LONGITUDINAL o CROSS_SECTIONAL). Solo se puede "
                    + "cambiar mientras el experimento sigue en DRAFT. Omitir si no se quiere cambiar.")
            String designType,
            @McpToolParam(required = false, description = "Nueva fecha/hora de inicio en ISO-8601. No se "
                    + "puede cambiar si el experimento ya esta ACTIVE o FINISHED. Omitir si no se quiere "
                    + "cambiar.")
            String startDate,
            @McpToolParam(required = false, description = "Nueva fecha/hora de fin en ISO-8601. Si el "
                    + "experimento esta ACTIVE, las fases existentes deben seguir cayendo dentro del "
                    + "nuevo rango. No se puede cambiar si esta FINISHED. Omitir si no se quiere cambiar.")
            String endDate,
            @McpToolParam(required = false, description = "Nuevo texto de consentimiento informado "
                    + "(maximo 5000 caracteres). Omitir si no se quiere cambiar.")
            String consentText,
            @McpToolParam(required = false, description = "Nuevo texto de debriefing (maximo 5000 "
                    + "caracteres). Omitir si no se quiere cambiar.")
            String debriefingText
    ) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            putIfPresent(body, "title", title);
            putIfPresent(body, "description", description);
            putIfPresent(body, "designType", designType);
            putIfPresent(body, "startDate", startDate);
            putIfPresent(body, "endDate", endDate);
            putIfPresent(body, "consentText", consentText);
            putIfPresent(body, "debriefingText", debriefingText);
            return platformClient.put("/api/experiments/" + experimentId, body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "consultar_identificacion_experimento",
            description = "Consulta la ficha de identificación metodológica de un experimento: identificador "
                    + "interno estable, identificador de protocolo, acrónimo, títulos público y científico, "
                    + "resumen breve y campos pendientes. La completitud estructural no equivale por sí sola "
                    + "a cumplimiento SPIRIT o CONSORT."
    )
    public JsonNode consultarIdentificacionExperimento(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId) {
        try {
            return platformClient.get("/api/experiments/" + experimentId + "/documentation/identification");
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "configurar_identificacion_experimento",
            description = "Completa la identificación metodológica estructurada de un experimento DRAFT. "
                    + "El título público está dirigido a participantes; el científico debe identificar con "
                    + "precisión población, intervención o exposición y diseño cuando corresponda. Una vez "
                    + "activado, los cambios deben gestionarse como enmienda y esta herramienta los rechaza."
    )
    public JsonNode configurarIdentificacionExperimento(
            @McpToolParam(required = true, description = "ID del experimento DRAFT.") Long experimentId,
            @McpToolParam(description = "Identificador externo o institucional del protocolo; opcional.")
            String protocolIdentifier,
            @McpToolParam(description = "Acrónimo del estudio; opcional, máximo 40 caracteres.") String acronym,
            @McpToolParam(required = true, description = "Título comprensible para público y participantes.")
            String publicTitle,
            @McpToolParam(required = true, description = "Título científico descriptivo y no promocional.")
            String scientificTitle,
            @McpToolParam(required = true, description = "Resumen breve del propósito, diseño y procedimientos.")
            String briefSummary) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            putIfPresent(body, "protocolIdentifier", protocolIdentifier);
            putIfPresent(body, "acronym", acronym);
            body.put("publicTitle", publicTitle);
            body.put("scientificTitle", scientificTitle);
            body.put("briefSummary", briefSummary);
            return platformClient.put("/api/experiments/" + experimentId + "/documentation/identification", body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "consultar_consentimiento_actual",
            description = "Devuelve la versión vigente e inmutable del consentimiento informado, incluido "
                    + "su número de versión y huella SHA-256. La aceptación en Epistelaris no sustituye la "
                    + "aprobación ética ni convierte el sistema en consentimiento electrónico regulado."
    )
    public JsonNode consultarConsentimientoActual(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId) {
        try {
            return platformClient.get("/api/experiments/" + experimentId + "/documentation/consent/current");
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "listar_versiones_consentimiento",
            description = "Lista el historial inmutable de consentimientos del experimento, con estado, "
                    + "motivo del cambio, necesidad de reconsentimiento, huella y número de aceptaciones."
    )
    public JsonNode listarVersionesConsentimiento(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId) {
        try {
            return platformClient.get("/api/experiments/" + experimentId + "/documentation/consent/versions");
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "consultar_cobertura_consentimiento",
            description = "Consulta la cobertura de la versión vigente: total de inscripciones, cuántas "
                    + "la aceptaron y qué inscripciones siguen pendientes. No interpreta la aceptación "
                    + "como aprobación ética ni como validez regulatoria."
    )
    public JsonNode consultarCoberturaConsentimiento(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId) {
        try {
            return platformClient.get("/api/experiments/" + experimentId
                    + "/documentation/consent/coverage");
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "publicar_version_consentimiento",
            description = "Publica una versión inmutable del consentimiento. La versión anterior se conserva "
                    + "como SUPERSEDED. Si ya existe una versión, el motivo del cambio es obligatorio. Marca "
                    + "requiresReconsent cuando el cambio deba ser aceptado también por participantes ya inscritos. "
                    + "Debe vincularse expresamente a una versión FROZEN del protocolo del mismo experimento. "
                    + "Esta operación no acredita aprobación ética o validez regulatoria."
    )
    public JsonNode publicarVersionConsentimiento(
            @McpToolParam(required = true, description = "ID del experimento no finalizado.") Long experimentId,
            @McpToolParam(required = true, description = "ID de la versión FROZEN del protocolo que rige este consentimiento.")
            Long protocolVersionId,
            @McpToolParam(required = true, description = "Título del documento.") String title,
            @McpToolParam(required = true, description = "Texto íntegro, máximo 20000 caracteres.") String content,
            @McpToolParam(description = "Motivo del cambio; obligatorio a partir de la versión 2.")
            String changeReason,
            @McpToolParam(required = true, description = "True si los inscritos deben aceptar esta nueva versión.")
            Boolean requiresReconsent) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("protocolVersionId", protocolVersionId);
            body.put("title", title);
            body.put("content", content);
            putIfPresent(body, "changeReason", changeReason);
            body.put("requiresReconsent", Boolean.TRUE.equals(requiresReconsent));
            return platformClient.post("/api/experiments/" + experimentId
                    + "/documentation/consent/versions", body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "agregar_grupo",
            description = "Agrega un grupo experimental a un experimento que sigue en DRAFT (borrador): "
                    + "POST /api/experiments/{id}/groups. Solo tiene sentido en experimentos con "
                    + "designType=BETWEEN_SUBJECTS o MIXED_SUBJECTS, que necesitan al menos 2 grupos antes de poder "
                    + "activarse. En otros tipos de diseno no hace falta usar esta herramienta."
    )
    public JsonNode agregarGrupo(
            @McpToolParam(required = true, description = "ID del experimento (en DRAFT) al que se agrega "
                    + "el grupo.")
            Long experimentId,
            @McpToolParam(required = true, description = "Nombre del grupo (maximo 100 caracteres), por "
                    + "ejemplo 'Grupo control' o 'Grupo experimental'.")
            String name,
            @McpToolParam(required = false, description = "Descripcion del grupo (maximo 500 caracteres). "
                    + "Opcional.")
            String description,
            @McpToolParam(required = false, description = "Color identificativo del grupo, texto corto "
                    + "(maximo 20 caracteres), por ejemplo un nombre de color o un codigo hex. Opcional.")
            String color
    ) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("name", name);
            putIfPresent(body, "description", description);
            putIfPresent(body, "color", color);
            return platformClient.post("/api/experiments/" + experimentId + "/groups", body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "editar_grupo",
            description = "Edita un grupo experimental existente: PUT /api/experiments/groups/{groupId}. "
                    + "A diferencia de editar_experimento/editar_fase, esta llamada reemplaza el grupo "
                    + "completo (no es parcial): hay que volver a enviar el nombre aunque no cambie. Solo "
                    + "funciona mientras el experimento al que pertenece el grupo sigue en DRAFT."
    )
    public JsonNode editarGrupo(
            @McpToolParam(required = true, description = "ID del grupo a editar.")
            Long groupId,
            @McpToolParam(required = true, description = "Nombre del grupo (maximo 100 caracteres). "
                    + "Obligatorio aunque no cambie.")
            String name,
            @McpToolParam(required = false, description = "Descripcion del grupo (maximo 500 caracteres). "
                    + "Opcional.")
            String description,
            @McpToolParam(required = false, description = "Color identificativo del grupo (maximo 20 "
                    + "caracteres). Opcional.")
            String color
    ) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("name", name);
            putIfPresent(body, "description", description);
            putIfPresent(body, "color", color);
            return platformClient.put("/api/experiments/groups/" + groupId, body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "configurar_diseno_mixto",
            description = "Configura un experimento MIXED_SUBJECTS despues de crear al menos dos grupos, "
                    + "una fase y sus preguntas. Define el factor entre sujetos, el factor intra-sujeto, "
                    + "sus condiciones y el contrabalanceo. La plataforma genera la matriz fase x condicion, "
                    + "normaliza los codigos y persiste secuencias separadamente dentro de cada brazo. "
                    + "Volver a llamar en DRAFT regenera la configuracion completa."
    )
    public JsonNode configurarDisenoMixto(
            @McpToolParam(required = true, description = "ID del experimento MIXED_SUBJECTS en DRAFT.")
            Long experimentId,
            @McpToolParam(required = true, description = "Nombre del factor entre sujetos, por ejemplo Brazo.")
            String betweenFactorName,
            @McpToolParam(required = true, description = "Nombre del factor intra-sujeto, por ejemplo Condicion de tarea.")
            String withinFactorName,
            @McpToolParam(required = true, description = "Nombres de dos o mas condiciones, en el orden metodologico previsto.")
            List<String> conditionNames,
            @McpToolParam(required = true, description = "Codigos estables correspondientes a conditionNames, por ejemplo A y B.")
            List<String> conditionCodes,
            @McpToolParam(required = true, description = "FIXED, LATIN_SQUARE o WILLIAMS. WILLIAMS es la opcion recomendada.")
            String sequenceMethod,
            @McpToolParam(required = true, description = "Semilla numerica reproducible para generar las secuencias.")
            Long seed
    ) {
        if (conditionNames == null || conditionCodes == null || conditionNames.size() != conditionCodes.size()) {
            ObjectNode error = objectMapper.createObjectNode();
            error.put("error", true);
            error.put("message", "conditionNames y conditionCodes deben tener la misma longitud");
            return error;
        }
        List<Map<String, String>> levels = new java.util.ArrayList<>();
        for (int i = 0; i < conditionNames.size(); i++) {
            levels.add(Map.of("name", conditionNames.get(i), "code", conditionCodes.get(i)));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("betweenFactorName", betweenFactorName);
        body.put("withinFactorName", withinFactorName);
        body.put("withinLevels", levels);
        body.put("sequenceMethod", sequenceMethod);
        body.put("seed", seed);
        try {
            return platformClient.put("/api/mixed-designs/experiments/" + experimentId, body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "configurar_factorial",
            description = "Configura una sola vez un experimento FACTORIAL en DRAFT. Define entre 2 y 4 factores "
                    + "entre sujetos, cada uno con 2 a 6 niveles, y una semilla reproducible. La plataforma genera "
                    + "el producto cartesiano como grupos, hasta 36 celdas; no crees grupos manualmente antes."
    )
    public JsonNode configurarFactorial(
            @McpToolParam(required = true, description = "ID del experimento FACTORIAL en DRAFT.") Long experimentId,
            @McpToolParam(required = true, description = "Nombres de 2 a 4 factores, en orden.") List<String> factorNames,
            @McpToolParam(required = true, description = "Una cadena por factor con 2 a 6 nombres separados por |.") List<String> levelNamesByFactor,
            @McpToolParam(required = true, description = "Una cadena por factor con codigos separados por | y paralelos a los nombres.") List<String> levelCodesByFactor,
            @McpToolParam(required = true, description = "Semilla numerica reproducible para desempatar la asignacion equilibrada.") Long seed
    ) {
        if (factorNames == null || levelNamesByFactor == null || levelCodesByFactor == null
                || factorNames.size() < 2 || factorNames.size() > 4
                || levelNamesByFactor.size() != factorNames.size() || levelCodesByFactor.size() != factorNames.size()) {
            ObjectNode error = objectMapper.createObjectNode();
            error.put("error", true);
            error.put("message", "Envia de 2 a 4 factores y una lista de nombres/codigos por cada factor");
            return error;
        }
        List<Map<String, Object>> factors = new ArrayList<>();
        int cellCount = 1;
        for (int factorIndex = 0; factorIndex < factorNames.size(); factorIndex++) {
            List<String> names = splitLevels(levelNamesByFactor.get(factorIndex));
            List<String> codes = splitLevels(levelCodesByFactor.get(factorIndex));
            if (names.size() < 2 || names.size() > 6 || names.size() != codes.size()) {
                ObjectNode error = objectMapper.createObjectNode();
                error.put("error", true);
                error.put("message", "Cada factor necesita entre 2 y 6 nombres y el mismo numero de codigos");
                return error;
            }
            cellCount *= names.size();
            List<Map<String, String>> levels = new ArrayList<>();
            for (int levelIndex = 0; levelIndex < names.size(); levelIndex++)
                levels.add(Map.of("name", names.get(levelIndex), "code", codes.get(levelIndex)));
            factors.add(Map.of("name", factorNames.get(factorIndex), "levels", levels));
        }
        if (cellCount > 36) {
            ObjectNode error = objectMapper.createObjectNode();
            error.put("error", true);
            error.put("message", "El producto factorial supera el maximo de 36 celdas");
            return error;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("factors", factors);
        body.put("seed", seed);
        try {
            return platformClient.post("/api/factorial-designs/experiments/" + experimentId, body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "configurar_factorial_2x2",
            description = "Alias compatible para crear el caso particular 2x2. Para factoriales nuevos usa configurar_factorial."
    )
    public JsonNode configurarFactorial2x2(
            @McpToolParam(required = true, description = "ID del experimento FACTORIAL en DRAFT.") Long experimentId,
            @McpToolParam(required = true, description = "Nombre del factor A.") String factorAName,
            @McpToolParam(required = true, description = "Dos nombres de nivel para A.") List<String> factorALevelNames,
            @McpToolParam(required = true, description = "Dos codigos de nivel para A.") List<String> factorALevelCodes,
            @McpToolParam(required = true, description = "Nombre del factor B.") String factorBName,
            @McpToolParam(required = true, description = "Dos nombres de nivel para B.") List<String> factorBLevelNames,
            @McpToolParam(required = true, description = "Dos codigos de nivel para B.") List<String> factorBLevelCodes,
            @McpToolParam(required = true, description = "Semilla reproducible.") Long seed
    ) {
        if (factorALevelNames == null || factorALevelCodes == null || factorBLevelNames == null || factorBLevelCodes == null
                || factorALevelNames.size() != 2 || factorALevelCodes.size() != 2
                || factorBLevelNames.size() != 2 || factorBLevelCodes.size() != 2) {
            ObjectNode error = objectMapper.createObjectNode();
            error.put("error", true); error.put("message", "Cada factor necesita exactamente dos nombres y dos codigos");
            return error;
        }
        return configurarFactorial(experimentId, List.of(factorAName, factorBName),
                List.of(String.join("|", factorALevelNames), String.join("|", factorBLevelNames)),
                List.of(String.join("|", factorALevelCodes), String.join("|", factorBLevelCodes)), seed);
    }

    private List<String> splitLevels(String value) {
        if (value == null) return List.of();
        return Arrays.stream(value.split("\\|", -1)).map(String::trim).filter(item -> !item.isEmpty()).toList();
    }

    @McpTool(
            name = "agregar_fase",
            description = "Agrega una fase a un experimento que sigue en DRAFT (borrador): POST "
                    + "/api/experiments/{id}/phases. El phaseOrder debe ser un entero >= 1, unico dentro "
                    + "del experimento, salvo fases paralelas de brazos distintos; si el diseno usa una unica linea temporal (PRETEST_POSTTEST o "
                    + "LONGITUDINAL), la fase con phaseOrder mas bajo debe tener tambien la fecha de "
                    + "inicio mas temprana. Requisitos minimos por tipo de diseno: PRETEST_POSTTEST "
                    + "necesita EXACTAMENTE 2 fases y cada una requiere endDate (para evitar solapamiento "
                    + "entre pretest y postest); WITHIN_SUBJECTS necesita al menos 2 fases (las "
                    + "condiciones); LONGITUDINAL necesita al menos 2 fases y todas con startDate; "
                    + "CROSS_SECTIONAL necesita EXACTAMENTE 1 fase; BETWEEN_SUBJECTS no exige un numero "
                    + "minimo de fases por si mismo, pero cada grupo debe terminar con al menos una fase "
                    + "asignada (usa groupId). BETWEEN_SUBJECTS puede incluir basal, postest y tantos "
                    + "seguimientos como requiera el protocolo; las fases expresan esos momentos y "
                    + "pueden ser comunes o especificas de grupo. PRETEST_POSTTEST y LONGITUDINAL son "
                    + "plantillas especializadas cuando no hay brazos asignados. Estas reglas se "
                    + "validan recien al llamar a "
                    + "activar_experimento, no al crear la fase. Recorda que cada fase necesita ademas al "
                    + "menos una pregunta (crear_pregunta) antes de poder activar el experimento. OJO con "
                    + "LONGITUDINAL: una fase sin endDate se trata como abierta indefinidamente para el "
                    + "chequeo de solapamiento, asi que si la primera fase no tiene endDate, ninguna fase "
                    + "posterior con startDate mas tardio va a poder crearse ni editarse sin chocar por "
                    + "solapamiento -- en la practica, ademas del startDate obligatorio, conviene poner "
                    + "tambien un endDate a cada fase longitudinal salvo la ultima."
    )
    public JsonNode agregarFase(
            @McpToolParam(required = true, description = "ID del experimento (en DRAFT) al que se agrega "
                    + "la fase.")
            Long experimentId,
            @McpToolParam(required = true, description = "Nombre de la fase, por ejemplo 'Pretest', "
                    + "'Postest' o 'Semana 1'.")
            String name,
            @McpToolParam(required = true, description = "Orden de la fase dentro del experimento, "
                    + "entero mayor o igual a 1. Solo puede repetirse en fases de grupos distintos.")
            Integer phaseOrder,
            @McpToolParam(required = false, description = "Fecha/hora de inicio en formato ISO-8601 "
                    + "(ejemplo: 2026-08-01T09:00:00). Obligatoria en la practica para el diseno "
                    + "LONGITUDINAL (todas las fases la necesitan).")
            String startDate,
            @McpToolParam(required = false, description = "Fecha/hora de fin en formato ISO-8601. "
                    + "OBLIGATORIA si el experimento es de tipo PRETEST_POSTTEST.")
            String endDate,
            @McpToolParam(required = false, description = "ID de un grupo ya creado en este experimento "
                    + "(con agregar_grupo), para asociar la fase a ese grupo. Relevante en disenos "
                    + "BETWEEN_SUBJECTS. Opcional.")
            Long groupId,
            @McpToolParam(required = false, description = "Rol metodologico: BASELINE, POST_INTERVENTION, FOLLOW_UP, INTERMEDIATE u OTHER.")
            String measurementRole,
            @McpToolParam(required = false, description = "Clave estable del momento de medicion. Usa exactamente la misma, por ejemplo MONTH_6, en las fases paralelas de todos los brazos que deban compararse.")
            String measurementKey,
            @McpToolParam(required = false, description = "IDs de fases anteriores que deben completarse antes de responder esta fase. Deben ser comunes o del mismo grupo.")
            List<Long> prerequisitePhaseIds
    ) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("name", name);
            body.put("phaseOrder", phaseOrder);
            putIfPresent(body, "startDate", startDate);
            putIfPresent(body, "endDate", endDate);
            putIfPresent(body, "groupId", groupId);
            putIfPresent(body, "measurementRole", measurementRole);
            putIfPresent(body, "measurementKey", measurementKey);
            putIfPresent(body, "prerequisitePhaseIds", prerequisitePhaseIds);
            return platformClient.post("/api/experiments/" + experimentId + "/phases", body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "editar_fase",
            description = "Edita una fase existente: PUT /api/experiments/phases/{phaseId}. Es una "
                    + "actualizacion parcial EXCEPTO por el nombre: la plataforma exige reenviar el "
                    + "nombre de la fase aunque no cambie (a diferencia de phaseOrder/fechas/grupo, que "
                    + "si son opcionales). Para quitarle el grupo asignado a una fase (en vez de "
                    + "cambiarlo por otro), enviar clearGroup=true en lugar de un groupId. Solo funciona "
                    + "mientras el experimento sigue en DRAFT."
    )
    public JsonNode editarFase(
            @McpToolParam(required = true, description = "ID de la fase a editar.")
            Long phaseId,
            @McpToolParam(required = true, description = "Nombre de la fase. La plataforma lo exige "
                    + "siempre, aunque no cambie: consulta consultar_experimento o consultar_preguntas_fase "
                    + "primero si no sabes el nombre actual.")
            String name,
            @McpToolParam(required = false, description = "Nuevo orden de la fase (entero >= 1; puede "
                    + "repetirse solo entre grupos distintos). Omitir si no cambia.")
            Integer phaseOrder,
            @McpToolParam(required = false, description = "Nueva fecha/hora de inicio en ISO-8601. Omitir "
                    + "si no cambia.")
            String startDate,
            @McpToolParam(required = false, description = "Nueva fecha/hora de fin en ISO-8601. Omitir si "
                    + "no cambia.")
            String endDate,
            @McpToolParam(required = false, description = "ID de un grupo para asociar (o reasociar) esta "
                    + "fase. Omitir si no se quiere cambiar el grupo actual.")
            Long groupId,
            @McpToolParam(required = false, description = "Poner en true para QUITAR el grupo actualmente "
                    + "asignado a la fase (dejarla sin grupo). No usar junto con groupId. Si se omite, "
                    + "equivale a false (no toca el grupo actual salvo que se indique groupId).")
            Boolean clearGroup,
            @McpToolParam(required = false, description = "Nuevo rol metodologico de medicion.")
            String measurementRole,
            @McpToolParam(required = false, description = "Nueva clave estable del momento de medicion.")
            String measurementKey,
            @McpToolParam(required = false, description = "Lista completa de IDs de prerequisitos; una lista vacia elimina todos.")
            List<Long> prerequisitePhaseIds,
            @McpToolParam(required = false, description = "True para eliminar el rol de medicion actual.")
            Boolean clearMeasurementRole,
            @McpToolParam(required = false, description = "True para eliminar la clave de medicion actual.")
            Boolean clearMeasurementKey
    ) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("name", name);
            putIfPresent(body, "phaseOrder", phaseOrder);
            putIfPresent(body, "startDate", startDate);
            putIfPresent(body, "endDate", endDate);
            putIfPresent(body, "groupId", groupId);
            body.put("clearGroup", clearGroup != null && clearGroup);
            putIfPresent(body, "measurementRole", measurementRole);
            putIfPresent(body, "measurementKey", measurementKey);
            putIfPresent(body, "prerequisitePhaseIds", prerequisitePhaseIds);
            body.put("clearMeasurementRole", clearMeasurementRole != null && clearMeasurementRole);
            body.put("clearMeasurementKey", clearMeasurementKey != null && clearMeasurementKey);
            return platformClient.put("/api/experiments/phases/" + phaseId, body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "crear_pregunta",
            description = "Agrega una pregunta a una fase: POST /api/questions/phases/{phaseId}. El tipo "
                    + "(type) debe ser exactamente uno de: TEXT (respuesta libre), NUMBER (numerica), "
                    + "SCALE (escala numerica con minValue y maxValue obligatorios), MULTIPLE_CHOICE "
                    + "(opcion multiple, requiere al menos 2 valores en options) o BOOLEAN (si/no). Cada "
                    + "fase necesita al menos una pregunta antes de poder activar el experimento "
                    + "(activar_experimento). No se pueden agregar preguntas a un experimento que ya "
                    + "tiene respuestas registradas de participantes."
    )
    public JsonNode crearPregunta(
            @McpToolParam(required = true, description = "ID de la fase a la que se agrega la pregunta.")
            Long phaseId,
            @McpToolParam(required = true, description = "Texto de la pregunta (maximo 1000 caracteres).")
            String text,
            @McpToolParam(required = true, description = "Tipo de pregunta: TEXT, NUMBER, SCALE, "
                    + "MULTIPLE_CHOICE o BOOLEAN.")
            String type,
            @McpToolParam(required = true, description = "Orden de la pregunta dentro de la fase, entero "
                    + ">= 1.")
            Integer questionOrder,
            @McpToolParam(required = false, description = "Lista de opciones de respuesta. OBLIGATORIA "
                    + "(minimo 2 elementos) si type=MULTIPLE_CHOICE; ignorada en los demas tipos.")
            List<String> options,
            @McpToolParam(required = false, description = "Valor minimo permitido. OBLIGATORIO junto con "
                    + "maxValue si type=SCALE.")
            Integer minValue,
            @McpToolParam(required = false, description = "Valor maximo permitido. OBLIGATORIO junto con "
                    + "minValue si type=SCALE. Debe ser mayor que minValue.")
            Integer maxValue,
            @McpToolParam(required = false, description = "Si la pregunta es obligatoria para el "
                    + "participante. Opcional, por defecto false.")
            Boolean required,
            @McpToolParam(required = false, description = "Marca esta pregunta como control de atencion "
                    + "(para detectar participantes que no leen). Opcional, por defecto false.")
            Boolean attentionCheck,
            @McpToolParam(required = false, description = "Respuesta esperada, solo relevante si la "
                    + "pregunta es un control de atencion. Opcional.")
            String expectedAnswer
    ) {
        try {
            Map<String, Object> body = buildQuestionBody(text, type, questionOrder, options, minValue,
                    maxValue, required, attentionCheck, expectedAnswer);
            return platformClient.post("/api/questions/phases/" + phaseId, body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "editar_pregunta",
            description = "Edita una pregunta existente: PUT /api/questions/{questionId}. A pesar de ser "
                    + "una actualizacion, la plataforma exige reenviar text y type igual que al crearla "
                    + "(no se pueden omitir). OJO: al editar NO se revalida que MULTIPLE_CHOICE tenga al "
                    + "menos 2 options ni que SCALE tenga minValue/maxValue -- esa validacion solo ocurre "
                    + "al crear, asi que hay que mantener esa coherencia a mano al editar. No se puede "
                    + "editar una pregunta de un experimento que ya tiene respuestas registradas."
    )
    public JsonNode editarPregunta(
            @McpToolParam(required = true, description = "ID de la pregunta a editar.")
            Long questionId,
            @McpToolParam(required = true, description = "Texto de la pregunta (maximo 1000 caracteres). "
                    + "Obligatorio, aunque no cambie.")
            String text,
            @McpToolParam(required = true, description = "Tipo de pregunta: TEXT, NUMBER, SCALE, "
                    + "MULTIPLE_CHOICE o BOOLEAN. Obligatorio, aunque no cambie.")
            String type,
            @McpToolParam(required = true, description = "Orden de la pregunta dentro de la fase, entero "
                    + ">= 1. Obligatorio, aunque no cambie.")
            Integer questionOrder,
            @McpToolParam(required = false, description = "Lista de opciones de respuesta. Mantener con "
                    + "al menos 2 elementos si type=MULTIPLE_CHOICE.")
            List<String> options,
            @McpToolParam(required = false, description = "Valor minimo permitido. Mantener presente (con "
                    + "maxValue) si type=SCALE.")
            Integer minValue,
            @McpToolParam(required = false, description = "Valor maximo permitido. Mantener presente (con "
                    + "minValue) si type=SCALE.")
            Integer maxValue,
            @McpToolParam(required = false, description = "Si la pregunta es obligatoria para el "
                    + "participante.")
            Boolean required,
            @McpToolParam(required = false, description = "Si es una pregunta de control de atencion.")
            Boolean attentionCheck,
            @McpToolParam(required = false, description = "Respuesta esperada para el control de "
                    + "atencion.")
            String expectedAnswer
    ) {
        try {
            Map<String, Object> body = buildQuestionBody(text, type, questionOrder, options, minValue,
                    maxValue, required, attentionCheck, expectedAnswer);
            return platformClient.put("/api/questions/" + questionId, body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "configurar_aleatorizacion",
            description = "Crea una nueva version DRAFT del plan de aleatorizacion para un experimento "
                    + "BETWEEN_SUBJECTS. Permite SIMPLE o PERMUTED_BLOCKS; exige todos los grupos y un "
                    + "peso entero por grupo. En bloques, usa al menos dos tamanos compatibles con la razon. "
                    + "No bloquea ni activa el experimento. "
                    + "Antes de escribir, resume muestra y razon, y pide confirmacion al investigador."
    )
    public JsonNode configurarAleatorizacion(
            @McpToolParam(required = true, description = "ID del experimento BETWEEN_SUBJECTS en DRAFT.") Long experimentId,
            @McpToolParam(required = true, description = "Muestra total planificada, entre 2 y 100000.") Integer plannedSampleSize,
            @McpToolParam(required = true, description = "IDs de todos los grupos, en orden estable.") List<Long> groupIds,
            @McpToolParam(required = true, description = "Pesos enteros paralelos a groupIds; 1,1 representa 1:1.") List<Integer> weights,
            @McpToolParam(description = "SIMPLE por defecto o PERMUTED_BLOCKS.") String algorithm,
            @McpToolParam(description = "Para PERMUTED_BLOCKS, al menos dos tamanos distintos y compatibles, por ejemplo 4,6,8 para 1:1.") List<Integer> blockSizes
    ) {
        if (groupIds == null || weights == null || groupIds.size() < 2 || groupIds.size() != weights.size()) {
            ObjectNode error = objectMapper.createObjectNode();
            error.put("error", true);
            error.put("message", "groupIds y weights deben incluir el mismo numero de grupos (al menos dos)");
            return error;
        }
        Map<Long, Integer> allocationWeights = new LinkedHashMap<>();
        for (int i = 0; i < groupIds.size(); i++) {
            if (groupIds.get(i) == null || weights.get(i) == null || weights.get(i) < 1) {
                ObjectNode error = objectMapper.createObjectNode();
                error.put("error", true);
                error.put("message", "Cada grupo y peso debe ser valido; los pesos empiezan en 1");
                return error;
            }
            allocationWeights.put(groupIds.get(i), weights.get(i));
        }
        String selectedAlgorithm = algorithm == null || algorithm.isBlank()
                ? "SIMPLE" : algorithm.trim().toUpperCase(java.util.Locale.ROOT);
        if (!selectedAlgorithm.equals("SIMPLE") && !selectedAlgorithm.equals("PERMUTED_BLOCKS")) {
            ObjectNode error = objectMapper.createObjectNode();
            error.put("error", true);
            error.put("message", "algorithm debe ser SIMPLE o PERMUTED_BLOCKS");
            return error;
        }
        if (selectedAlgorithm.equals("PERMUTED_BLOCKS")
                && (blockSizes == null || blockSizes.size() < 2)) {
            ObjectNode error = objectMapper.createObjectNode();
            error.put("error", true);
            error.put("message", "PERMUTED_BLOCKS necesita al menos dos tamanos de bloque");
            return error;
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("algorithm", selectedAlgorithm);
            payload.put("plannedSampleSize", plannedSampleSize);
            payload.put("allocationWeights", allocationWeights);
            if (selectedAlgorithm.equals("PERMUTED_BLOCKS")) payload.put("blockSizes", blockSizes);
            return platformClient.post("/api/allocation/experiments/" + experimentId, payload);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(name = "consultar_aleatorizacion",
            description = "Consulta version, estado, razon, capacidad y consumo del plan. Nunca devuelve "
                    + "la secuencia, la proxima asignacion ni la entropia secreta.")
    public JsonNode consultarAleatorizacion(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId) {
        try {
            return platformClient.get("/api/allocation/experiments/" + experimentId);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(name = "simular_aleatorizacion",
            description = "Ejecuta una simulacion independiente del plan DRAFT y devuelve solo balance "
                    + "agregado. No genera, revela ni modifica la secuencia real.")
    public JsonNode simularAleatorizacion(
            @McpToolParam(required = true, description = "ID del experimento con plan DRAFT.") Long experimentId) {
        try {
            return platformClient.post("/api/allocation/experiments/" + experimentId + "/simulate", Map.of());
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(name = "bloquear_aleatorizacion",
            description = "Genera y bloquea irreversiblemente la secuencia real. Queda oculta y se consume "
                    + "al inscribir participantes. Pide confirmacion explicita inmediatamente antes: luego "
                    + "no se pueden cambiar muestra, grupos, pesos ni algoritmo.")
    public JsonNode bloquearAleatorizacion(
            @McpToolParam(required = true, description = "ID del experimento cuyo plan se va a bloquear.") Long experimentId) {
        try {
            return platformClient.post("/api/allocation/experiments/" + experimentId + "/lock", Map.of());
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(name = "consultar_auditoria_aleatorizacion",
            description = "Consulta el registro cronologico e inmutable de configuracion, bloqueo y "
                    + "asignaciones ya consumadas. No revela asignaciones futuras ni secretos del plan.")
    public JsonNode consultarAuditoriaAleatorizacion(
            @McpToolParam(required = true, description = "ID del experimento.") Long experimentId) {
        try {
            return platformClient.get("/api/allocation/experiments/" + experimentId + "/audit");
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "activar_experimento",
            description = "Activa un experimento, pasandolo de DRAFT a ACTIVE: PATCH "
                    + "/api/experiments/{id}/status con {\"status\":\"ACTIVE\"}. IMPORTANTE: antes de "
                    + "llamar a esta herramienta, confirma explicitamente con el usuario en lenguaje "
                    + "llano que quiere activar el experimento ahora mismo (por ejemplo: 'Esto va a dejar "
                    + "el experimento listo para recibir participantes y ya no vas a poder cambiar "
                    + "grupos, fases ni preguntas. ¿Confirmas que queres activarlo?') - no la llames "
                    + "automaticamente solo porque el usuario termino de configurar algo, es una "
                    + "transicion de estado que no se puede revertir (no se puede volver de ACTIVE a "
                    + "DRAFT). Este es tambien el momento en que la plataforma valida de verdad toda la "
                    + "estructura del diseno (numero minimo de grupos/fases segun el tipo, que cada fase "
                    + "tenga al menos una pregunta configurada, fechas coherentes con el orden de las "
                    + "fases, etc.) - crear el experimento, sus grupos, sus fases o sus preguntas NO "
                    + "valida estas reglas de antemano. Si la plataforma rechaza la activacion, el "
                    + "mensaje de error explica exactamente que falta corregir: traduce ese mensaje al "
                    + "usuario y ayudalo a corregirlo, no te limites a repetirlo. Antes de pedir la "
                    + "confirmacion final, consulta guia_protocolo_investigacion y presenta su semaforo: "
                    + "no actives con bloqueos ROJOS y explica que la validacion tecnica del backend no "
                    + "equivale a aprobacion etica, estadistica, legal o regulatoria."
    )
    public JsonNode activarExperimento(
            @McpToolParam(required = true, description = "ID del experimento (en DRAFT) a activar.")
            Long experimentId
    ) {
        try {
            Map<String, Object> body = Map.of("status", "ACTIVE");
            return platformClient.patch("/api/experiments/" + experimentId + "/status", body);
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    @McpTool(
            name = "finalizar_experimento",
            description = "Finaliza un experimento, pasandolo de ACTIVE a FINISHED: POST "
                    + "/api/experiments/{id}/finish. IMPORTANTE: antes de llamar a esta herramienta, "
                    + "confirma explicitamente con el usuario en lenguaje llano que quiere finalizarlo "
                    + "ahora (por ejemplo: 'Esto va a cerrar la recoleccion de datos: ningun participante "
                    + "va a poder seguir respondiendo. ¿Confirmas que ya terminaste de recolectar datos y "
                    + "queres finalizarlo?') - no la llames automaticamente. Es una transicion de estado "
                    + "irreversible (no se puede volver de FINISHED a ACTIVE, ni reabrir el experimento). "
                    + "No borra ningun dato: las respuestas ya recolectadas siguen disponibles para "
                    + "consultar_respuestas y consultar_estadisticas despues de finalizar. Solo funciona "
                    + "si el experimento esta actualmente ACTIVE."
    )
    public JsonNode finalizarExperimento(
            @McpToolParam(required = true, description = "ID del experimento (en ACTIVE) a finalizar.")
            Long experimentId
    ) {
        try {
            return platformClient.post("/api/experiments/" + experimentId + "/finish", Map.of());
        } catch (PlatformApiException e) {
            return errorNode(e);
        }
    }

    private Map<String, Object> buildQuestionBody(String text, String type, Integer questionOrder,
            List<String> options, Integer minValue, Integer maxValue, Boolean required,
            Boolean attentionCheck, String expectedAnswer) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("text", text);
        body.put("type", type);
        body.put("questionOrder", questionOrder);
        putIfPresent(body, "options", options);
        putIfPresent(body, "minValue", minValue);
        putIfPresent(body, "maxValue", maxValue);
        putIfPresent(body, "required", required);
        putIfPresent(body, "attentionCheck", attentionCheck);
        putIfPresent(body, "expectedAnswer", expectedAnswer);
        return body;
    }

    private void putIfPresent(Map<String, Object> body, String key, Object value) {
        if (value != null) {
            body.put(key, value);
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
