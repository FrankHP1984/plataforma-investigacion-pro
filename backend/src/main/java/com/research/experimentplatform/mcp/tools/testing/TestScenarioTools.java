package com.research.experimentplatform.mcp.tools.testing;

import com.research.experimentplatform.mcp.auth.CurrentPlatformKeyResolver;
import com.research.experimentplatform.model.MockResponseSchedule;
import com.research.experimentplatform.model.MockResponseScheduleStatus;
import com.research.experimentplatform.model.TestScenario;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.MockResponseScheduleRepository;
import com.research.experimentplatform.repository.TestScenarioRepository;
import com.research.experimentplatform.service.ApiKeyService;
import com.research.experimentplatform.service.testing.MockResponseDripService;
import com.research.experimentplatform.service.testing.TestScenarioService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import com.research.experimentplatform.config.AppEnvironment;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Herramientas MCP del Banco de Pruebas (ver PLAN_BANCO_DE_PRUEBAS.md), en el mismo servidor MCP
 * "mcp-investigacion" que ya usa el resto de la plataforma -- la versión de Spring AI en uso solo
 * soporta un servidor MCP por aplicación, así que se añaden como clase de herramientas nueva en
 * vez de levantar un segundo servidor. A diferencia de las demás clases de mcp/tools/, estas NO
 * llaman a PlatformClient (no hay HTTP de por medio): invocan TestScenarioService directamente,
 * en el mismo proceso -- decisión tomada para no tocar los @PreAuthorize de los controllers
 * existentes (ver el plan técnico).
 *
 * Cada método empieza resolviendo quién llama (misma clave pit_... que usan las demás
 * herramientas MCP, vía CurrentPlatformKeyResolver + ApiKeyService) y comprobando
 * role == TESTER. Esta guarda vive solo aquí: ninguna otra herramienta, controller o servicio
 * queda tocado por su existencia.
 *
 * En produccion ni siquiera se registran (APP_ENVIRONMENT, ver AppEnvironment): el Banco de
 * Pruebas vive en staging, y un cliente MCP conectado a produccion no debe ver estas herramientas.
 */
@Component
@ConditionalOnExpression(AppEnvironment.TEST_BENCH_ENABLED_EXPRESSION)
public class TestScenarioTools {

    private static final Pattern SAFE_TEMPLATE_NAME = Pattern.compile("^[a-zA-Z0-9_-]+$");
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final TestScenarioService testScenarioService;
    private final TestScenarioRepository testScenarioRepository;
    private final MockResponseScheduleRepository mockResponseScheduleRepository;
    private final MockResponseDripService mockResponseDripService;
    private final ApiKeyService apiKeyService;
    private final CurrentPlatformKeyResolver keyResolver;
    private final ObjectMapper objectMapper;

    @Value("${testing.scenarios.path:classpath:testing/scenarios}")
    private String scenariosPath;

    public TestScenarioTools(TestScenarioService testScenarioService,
                              TestScenarioRepository testScenarioRepository,
                              MockResponseScheduleRepository mockResponseScheduleRepository,
                              MockResponseDripService mockResponseDripService,
                              ApiKeyService apiKeyService,
                              CurrentPlatformKeyResolver keyResolver,
                              ObjectMapper objectMapper) {
        this.testScenarioService = testScenarioService;
        this.testScenarioRepository = testScenarioRepository;
        this.mockResponseScheduleRepository = mockResponseScheduleRepository;
        this.mockResponseDripService = mockResponseDripService;
        this.apiKeyService = apiKeyService;
        this.keyResolver = keyResolver;
        this.objectMapper = objectMapper;
    }

    @McpTool(name = "listar_plantillas_prueba",
            description = "Lista las plantillas de estudio disponibles en el Banco de Pruebas "
                    + "(testing/scenarios/*.json), con su tipo de diseño y titulo. Usa el nombre "
                    + "de plantilla devuelto (sin extension .json) para crear_escenario_prueba.")
    public JsonNode listarPlantillas() {
        Optional<User> tester = requireTester();
        if (tester.isEmpty()) {
            return errorNode("Esta herramienta solo puede usarla una cuenta con rol TESTER.");
        }
        ArrayNode array = objectMapper.createArrayNode();
        Resource[] files;
        try {
            files = new PathMatchingResourcePatternResolver().getResources(scenariosPath + "/*.json");
        } catch (IOException e) {
            return errorNode("No se pudieron listar las plantillas en " + scenariosPath + ": " + e.getMessage());
        }
        Arrays.sort(files, Comparator.comparing(r -> String.valueOf(r.getFilename())));
        for (Resource file : files) {
            try {
                var template = testScenarioService.readTemplate(scenariosPath + "/" + file.getFilename());
                ObjectNode node = objectMapper.createObjectNode();
                node.put("plantilla", template.templateId());
                node.put("designType", template.designType().name());
                node.put("titulo", template.title());
                node.put("participantes", template.participantCount());
                array.add(node);
            } catch (Exception e) {
                // Un fichero mal formado no debe tumbar el listado entero de los demás.
            }
        }
        return array;
    }

    @McpTool(name = "crear_escenario_prueba",
            description = "Materializa una plantilla del Banco de Pruebas en un experimento real, "
                    + "completo y FINISHED: crea la estructura (fases, grupos, preguntas), la activa, "
                    + "inscribe participantes sinteticos y genera sus respuestas con una distribucion "
                    + "estadistica reproducible. Solo puede usarla una cuenta TESTER, y solo puede tocar "
                    + "experimentos que esa misma cuenta posea. Tarda: para disenos con fases fechadas y "
                    + "sin contrabalanceo puede tardar decenas de segundos (espera deliberadamente entre "
                    + "fases para que las fechas historicas resultantes no se solapen sin mockear el reloj).")
    public JsonNode crearEscenarioPrueba(
            @McpToolParam(required = true, description = "Nombre de la plantilla (sin extension .json), "
                    + "tal y como lo devuelve listar_plantillas_prueba.") String plantilla) {
        Optional<User> tester = requireTester();
        if (tester.isEmpty()) {
            return errorNode("Esta herramienta solo puede usarla una cuenta con rol TESTER.");
        }
        if (!SAFE_TEMPLATE_NAME.matcher(plantilla).matches()) {
            return errorNode("Nombre de plantilla invalido.");
        }
        try {
            TestScenario scenario = testScenarioService.materialize(
                    scenariosPath + "/" + plantilla + ".json", tester.get());
            return scenarioNode(scenario);
        } catch (RuntimeException e) {
            return errorNode(e.getMessage());
        }
    }

    @McpTool(name = "resetear_escenario_prueba",
            description = "Borra un escenario del Banco de Pruebas ya materializado (experimento, "
                    + "participantes sinteticos y respuestas) y lo vuelve a generar con la misma semilla "
                    + "aleatoria -- el resultado es identico al original. Solo puede resetear escenarios "
                    + "que pertenezcan a la cuenta TESTER que llama.")
    public JsonNode resetearEscenarioPrueba(
            @McpToolParam(required = true, description = "ID del escenario (el que devuelve crear_escenario_prueba o listar_escenarios_prueba).") Long escenarioId) {
        Optional<User> tester = requireTester();
        if (tester.isEmpty()) {
            return errorNode("Esta herramienta solo puede usarla una cuenta con rol TESTER.");
        }
        Optional<TestScenario> existing = testScenarioRepository.findById(escenarioId);
        if (existing.isEmpty()) {
            return errorNode("No existe ningun escenario con id " + escenarioId + ".");
        }
        if (!existing.get().getOwner().getId().equals(tester.get().getId())) {
            return errorNode("Ese escenario no pertenece a tu cuenta.");
        }
        String templateId = existing.get().getTemplateId();
        try {
            TestScenario scenario = testScenarioService.reset(
                    escenarioId, scenariosPath + "/" + templateId + ".json");
            return scenarioNode(scenario);
        } catch (RuntimeException e) {
            return errorNode(e.getMessage());
        }
    }

    @McpTool(name = "listar_escenarios_prueba",
            description = "Lista los escenarios del Banco de Pruebas que ya ha materializado la cuenta TESTER que llama, con su experimento, estado y fecha de creacion.")
    public JsonNode listarEscenariosPrueba() {
        Optional<User> tester = requireTester();
        if (tester.isEmpty()) {
            return errorNode("Esta herramienta solo puede usarla una cuenta con rol TESTER.");
        }
        List<TestScenario> scenarios = testScenarioRepository.findByOwnerId(tester.get().getId());
        ArrayNode array = objectMapper.createArrayNode();
        for (TestScenario scenario : scenarios) {
            array.add(scenarioNode(scenario));
        }
        return array;
    }

    @McpTool(name = "programar_respuestas_diferidas",
            description = "Como crear_escenario_prueba, pero en vez de responder todo ya mismo "
                    + "PROGRAMA cada respuesta para inyectarse mas adelante, repartida a lo largo del "
                    + "tiempo indicado -- para probar la plataforma con datos entrando en vivo (barras "
                    + "de progreso, estadisticas actualizandose...). El experimento queda ACTIVE, no "
                    + "FINISHED; pasa a FINISHED solo automaticamente cuando ya no queda ninguna respuesta "
                    + "pendiente. Requiere que testing.drip.enabled este activo en el servidor para que el "
                    + "goteo avance solo -- si no, usa forzar_tick_scheduler para inyectar manualmente lo "
                    + "que ya haya vencido.")
    public JsonNode programarRespuestasDiferidas(
            @McpToolParam(required = true, description = "Nombre de la plantilla (sin extension .json).") String plantilla,
            @McpToolParam(required = true, description = "Minutos totales en los que se reparten las respuestas.") Integer minutosTotales) {
        Optional<User> tester = requireTester();
        if (tester.isEmpty()) {
            return errorNode("Esta herramienta solo puede usarla una cuenta con rol TESTER.");
        }
        if (!SAFE_TEMPLATE_NAME.matcher(plantilla).matches()) {
            return errorNode("Nombre de plantilla invalido.");
        }
        if (minutosTotales == null || minutosTotales < 1) {
            return errorNode("minutosTotales debe ser al menos 1.");
        }
        try {
            TestScenario scenario = testScenarioService.materializeWithDrip(
                    scenariosPath + "/" + plantilla + ".json", tester.get(), minutosTotales * 60L);
            return scenarioNode(scenario);
        } catch (RuntimeException e) {
            return errorNode(e.getMessage());
        }
    }

    @McpTool(name = "forzar_tick_scheduler",
            description = "Inyecta ya mismo todas las respuestas programadas que ya hayan vencido, sin "
                    + "esperar al siguiente tick automatico ni a que testing.drip.enabled este activo. "
                    + "Util para probar el goteo sin paciencia. Solo afecta a tus propios escenarios.")
    public JsonNode forzarTickScheduler() {
        Optional<User> tester = requireTester();
        if (tester.isEmpty()) {
            return errorNode("Esta herramienta solo puede usarla una cuenta con rol TESTER.");
        }
        // Acotado al TESTER que llama: el resto de herramientas ya comprueban la propiedad del
        // escenario, y sin este filtro esta seria la unica que actua sobre datos de otros.
        int injected = mockResponseDripService.runDueRowsForOwner(tester.get().getId());
        ObjectNode node = objectMapper.createObjectNode();
        node.put("respuestasInyectadas", injected);
        return node;
    }

    @McpTool(name = "consultar_cola_pendiente",
            description = "Cuantas respuestas programadas quedan pendientes (y cuantas ya se inyectaron) "
                    + "para un escenario del Banco de Pruebas, y cuando esta prevista la proxima.")
    public JsonNode consultarColaPendiente(
            @McpToolParam(required = true, description = "ID del escenario.") Long escenarioId) {
        Optional<User> tester = requireTester();
        if (tester.isEmpty()) {
            return errorNode("Esta herramienta solo puede usarla una cuenta con rol TESTER.");
        }
        Optional<TestScenario> existing = testScenarioRepository.findById(escenarioId);
        if (existing.isEmpty()) {
            return errorNode("No existe ningun escenario con id " + escenarioId + ".");
        }
        if (!existing.get().getOwner().getId().equals(tester.get().getId())) {
            return errorNode("Ese escenario no pertenece a tu cuenta.");
        }
        List<MockResponseSchedule> all = mockResponseScheduleRepository
                .findByTestScenarioIdOrderByScheduledAtAsc(escenarioId);
        long pending = all.stream().filter(r -> r.getStatus() == MockResponseScheduleStatus.PENDING).count();
        long injected = all.size() - pending;
        ObjectNode node = objectMapper.createObjectNode();
        node.put("pendientes", pending);
        node.put("inyectadas", injected);
        all.stream()
                .filter(r -> r.getStatus() == MockResponseScheduleStatus.PENDING)
                .findFirst()
                .ifPresent(next -> node.put("proximaProgramadaPara", next.getScheduledAt().format(TIMESTAMP_FORMAT)));
        return node;
    }

    private ObjectNode scenarioNode(TestScenario scenario) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("escenarioId", scenario.getId());
        node.put("plantilla", scenario.getTemplateId());
        node.put("experimentoId", scenario.getExperiment().getId());
        node.put("experimentoTitulo", scenario.getExperiment().getTitle());
        node.put("estadoExperimento", scenario.getExperiment().getStatus().name());
        node.put("estadoEscenario", scenario.getStatus().name());
        node.put("creadoEl", scenario.getCreatedAt().format(TIMESTAMP_FORMAT));
        return node;
    }

    private Optional<User> requireTester() {
        String pitKey;
        try {
            pitKey = keyResolver.get();
        } catch (IllegalStateException e) {
            return Optional.empty();
        }
        return apiKeyService.authenticateAndTouch(pitKey)
                .filter(user -> user.getRole() == UserRole.TESTER);
    }

    private ObjectNode errorNode(String message) {
        ObjectNode error = objectMapper.createObjectNode();
        error.put("error", true);
        error.put("message", message);
        return error;
    }
}
