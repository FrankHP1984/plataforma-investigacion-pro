package com.research.experimentplatform.service.testing;

import com.research.experimentplatform.dto.*;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.MockResponseScheduleRepository;
import com.research.experimentplatform.repository.ParticipantRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.TestScenarioRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.service.*;
import com.research.experimentplatform.service.testing.template.ScenarioTemplate;
import jakarta.persistence.EntityManager;
import org.apache.commons.math3.distribution.NormalDistribution;
import org.apache.commons.math3.random.MersenneTwister;
import org.apache.commons.math3.random.RandomGenerator;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Orquestador del Banco de Pruebas (ver PLAN_BANCO_DE_PRUEBAS.md). Materializa una plantilla de
 * testing/scenarios/*.json en un experimento real y FINISHED, con participantes e inscripciones
 * sintéticas y respuestas generadas con una distribución estadística reproducible (no ruido
 * uniforme), llamando a los mismos servicios de dominio que usaría un investigador real
 * (ExperimentService, PhaseService, GroupService, QuestionService, EnrollmentService,
 * ResponseService, AllocationService, FactorialDesignService, MixedDesignService) — decisión
 * confirmada con el usuario: cero llamadas HTTP, cero cambios en los @PreAuthorize de los
 * controllers, pero toda la validación de negocio real se ejerce igual, incluyendo:
 *
 *   - BETWEEN_SUBJECTS exige que cada grupo tenga al menos una fase propia (BetweenSubjectsRules):
 *     se crea una copia de cada fase de la plantilla POR GRUPO, no una fase compartida.
 *   - WITHIN_SUBJECTS asigna un orden de fases contrabalanceado por participante
 *     (Enrollment.phaseSequence, ver WithinSubjectsRules.onParticipantEnrolled): las respuestas
 *     se envían en ESE orden, no en el orden en que se crearon las fases.
 *   - La asignación a grupo varía por diseño: BETWEEN_SUBJECTS la hace EnrollmentService solo
 *     automáticamente (grupo null al inscribir), FACTORIAL la hace FactorialRules al inscribir
 *     (grupo null también), MIXED_SUBJECTS no tiene asignación automática — aquí se reparte por
 *     round-robin al inscribir.
 *
 * Truco de fechas: ResponseValidator.validateTimeWindow rechaza una respuesta si la fase ya
 * "terminó" según el reloj real. Para poder generar un estudio con fechas históricas (así se ve
 * un experimento realmente terminado en la UI) sin mockear el reloj, las fases se crean con una
 * ventana provisional abierta ahora mismo, se activa y se responde con esa ventana válida, y solo
 * al final — con todas las respuestas ya guardadas — se reescriben las fechas a las que pide la
 * plantilla (ver backdatePhaseDates). Cambiar Phase.startDate/endDate directamente por
 * repositorio, sin pasar por PhaseService, es intencional: PhaseService exige DRAFT y aquí el
 * experimento ya está ACTIVE/FINISHED.
 */
@Service
public class TestScenarioService {

    private static final String MOCK_EMAIL_DOMAIN = "banco-pruebas.local";
    private static final long ROUND_INTERVAL_SECONDS = 30;

    // Ancho de la ventana provisional de cada ronda durante la siembra sincrona. Tiene que cubrir
    // lo que tarde en enviarse la ronda entera: con 30s bastaba contra una base de datos local,
    // pero en produccion (Supabase via pooler) sembrar 60-80 participantes tarda mas, la ventana se
    // cerraba a mitad y la siguiente respuesta moria con "Esta fase ya ha finalizado" en los disenos
    // con control de fechas. Es holgado a proposito: no cuesta nada, porque estas fechas son
    // transitorias y backdatePhaseDates las reescribe al final con las historicas de la plantilla.
    private static final long ROUND_WINDOW_SECONDS = 3600;

    private final TestScenarioRepository testScenarioRepository;
    private final ExperimentRepository experimentRepository;
    private final PhaseRepository phaseRepository;
    private final ParticipantRepository participantRepository;
    private final UserRepository userRepository;
    private final ExperimentService experimentService;
    private final PhaseService phaseService;
    private final GroupService groupService;
    private final QuestionService questionService;
    private final EnrollmentService enrollmentService;
    private final ResponseService responseService;
    private final FactorialDesignService factorialDesignService;
    private final MixedDesignService mixedDesignService;
    private final AllocationService allocationService;
    private final ConsentDocumentService consentDocumentService;
    private final MockResponseScheduleRepository mockResponseScheduleRepository;
    private final ObjectMapper objectMapper;
    private final EntityManager entityManager;

    public TestScenarioService(TestScenarioRepository testScenarioRepository,
                                ExperimentRepository experimentRepository,
                                PhaseRepository phaseRepository,
                                ParticipantRepository participantRepository,
                                UserRepository userRepository,
                                ExperimentService experimentService,
                                PhaseService phaseService,
                                GroupService groupService,
                                QuestionService questionService,
                                EnrollmentService enrollmentService,
                                ResponseService responseService,
                                FactorialDesignService factorialDesignService,
                                MixedDesignService mixedDesignService,
                                AllocationService allocationService,
                                ConsentDocumentService consentDocumentService,
                                MockResponseScheduleRepository mockResponseScheduleRepository,
                                ObjectMapper objectMapper,
                                EntityManager entityManager) {
        this.testScenarioRepository = testScenarioRepository;
        this.experimentRepository = experimentRepository;
        this.phaseRepository = phaseRepository;
        this.participantRepository = participantRepository;
        this.userRepository = userRepository;
        this.experimentService = experimentService;
        this.phaseService = phaseService;
        this.groupService = groupService;
        this.questionService = questionService;
        this.enrollmentService = enrollmentService;
        this.responseService = responseService;
        this.factorialDesignService = factorialDesignService;
        this.mixedDesignService = mixedDesignService;
        this.allocationService = allocationService;
        this.consentDocumentService = consentDocumentService;
        this.mockResponseScheduleRepository = mockResponseScheduleRepository;
        this.objectMapper = objectMapper;
        this.entityManager = entityManager;
    }

    // ---- Lectura de plantillas -------------------------------------------------------------

    public ScenarioTemplate readTemplate(String location) {
        try {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            byte[] bytes = resolver.getResource(location).getContentAsByteArray();
            return objectMapper.readValue(bytes, ScenarioTemplate.class);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer la plantilla de escenario " + location, e);
        }
    }

    // ---- Ciclo de vida ----------------------------------------------------------------------

    @Transactional
    public TestScenario materialize(String location, User owner) {
        ScenarioTemplate template = readTemplate(location);
        long seed = ThreadLocalRandom.current().nextLong();
        return build(template, owner, seed);
    }

    @Transactional
    public TestScenario reset(Long scenarioId, String location) {
        TestScenario scenario = testScenarioRepository.findById(scenarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Escenario de prueba no encontrado"));
        User owner = scenario.getOwner();
        long seed = scenario.getRandomSeed();
        ScenarioTemplate template = readTemplate(location);

        deleteScenarioData(scenario);

        return build(template, owner, seed);
    }

    // ---- Fase 3: goteo en vivo --------------------------------------------------------------

    // Igual que materialize(), pero en vez de responder ya mismo programa cada respuesta para
    // inyectarse mas adelante (MockResponseDripService.tick() la envia via ResponseService
    // cuando le toca). El experimento se deja ACTIVE -- se pasa a FINISHED solo, y
    // automaticamente, cuando ya no queda ninguna fila PENDING de este escenario.
    @Transactional
    public TestScenario materializeWithDrip(String location, User owner, long totalDripSeconds) {
        ScenarioTemplate template = readTemplate(location);
        long seed = ThreadLocalRandom.current().nextLong();
        return buildWithDrip(template, owner, seed, Math.max(totalDripSeconds, ROUND_INTERVAL_SECONDS));
    }

    private TestScenario buildWithDrip(ScenarioTemplate template, User owner, long seed, long totalDripSeconds) {
        RandomGenerator rng = new MersenneTwister(seed);
        String supabaseId = owner.getSupabaseId();

        ExperimentDTO experimentDto = experimentService.createExperiment(
                new CreateExperimentRequest(template.title(), template.description(), template.designType(),
                        null, null, template.consentText(), template.debriefingText()),
                supabaseId);
        Long experimentId = experimentDto.getId();

        List<Long> groupIds = new ArrayList<>();
        boolean createsOwnGroups = template.groups() != null && template.designType() != DesignType.FACTORIAL;
        if (createsOwnGroups) {
            for (String groupName : template.groups()) {
                CreateGroupRequest groupReq = new CreateGroupRequest();
                groupReq.setName(groupName);
                groupIds.add(groupService.createGroup(experimentId, groupReq, supabaseId).getId());
            }
        }

        boolean phasePerGroup = template.designType() == DesignType.BETWEEN_SUBJECTS && !groupIds.isEmpty();
        List<Long> groupsForPhaseCreation = phasePerGroup ? groupIds : Collections.singletonList(null);

        // A diferencia de build() (ROUND_INTERVAL_SECONDS fijo, pensado para responder todo en
        // segundos), aqui cada ronda reparte el tiempo total de goteo entre las fases de la
        // plantilla -- las respuestas de esa fase se programan en algun punto dentro de su propia
        // ventana, no todas de golpe.
        long roundSpanSeconds = Math.max(ROUND_INTERVAL_SECONDS,
                totalDripSeconds / Math.max(template.phases().size(), 1));

        LocalDateTime now = LocalDateTime.now();
        List<BuiltPhase> builtPhases = new ArrayList<>();
        for (Long targetGroupId : groupsForPhaseCreation) {
            int templatePhaseIndex = 0;
            for (ScenarioTemplate.PhaseTemplate phaseTemplate : template.phases()) {
                CreatePhaseRequest phaseReq = new CreatePhaseRequest();
                phaseReq.setName(phaseTemplate.name());
                phaseReq.setPhaseOrder(phaseTemplate.phaseOrder());
                phaseReq.setGroupId(targetGroupId);
                if (phaseTemplate.startOffsetDays() != null || phaseTemplate.endOffsetDays() != null) {
                    LocalDateTime roundStart = now.plusSeconds(roundSpanSeconds * templatePhaseIndex - 2);
                    phaseReq.setStartDate(roundStart);
                    phaseReq.setEndDate(roundStart.plusSeconds(roundSpanSeconds - 1));
                }
                PhaseDTO phaseDto = phaseService.createPhase(experimentId, phaseReq, supabaseId);

                List<BuiltQuestion> builtQuestions = new ArrayList<>();
                for (ScenarioTemplate.QuestionTemplate qt : phaseTemplate.questions()) {
                    CreateQuestionRequest qr = new CreateQuestionRequest();
                    qr.setText(qt.text());
                    qr.setType(qt.type());
                    qr.setOptions(qt.options());
                    qr.setMinValue(qt.minValue());
                    qr.setMaxValue(qt.maxValue());
                    qr.setRequired(qt.required());
                    qr.setQuestionOrder(qt.questionOrder());
                    QuestionDTO questionDto = questionService.createQuestion(phaseDto.getId(), qr, supabaseId);
                    builtQuestions.add(new BuiltQuestion(questionDto, qt));
                }
                builtPhases.add(new BuiltPhase(phaseDto.getId(), targetGroupId, templatePhaseIndex, builtQuestions, null,
                        phaseTemplate.startOffsetDays(), phaseTemplate.endOffsetDays()));
                templatePhaseIndex++;
            }
        }

        entityManager.flush();
        entityManager.clear();

        boolean isMixed = template.designType() == DesignType.MIXED_SUBJECTS && template.mixed() != null;
        int withinLevelCount = 0;
        if (template.designType() == DesignType.FACTORIAL && template.factorial() != null) {
            groupIds = configureFactorial(template, experimentId, seed, supabaseId);
        }
        if (isMixed) {
            withinLevelCount = template.mixed().withinLevels().size();
            builtPhases = configureMixed(template, experimentId, seed, supabaseId, builtPhases);
        }

        if (template.designType() == DesignType.BETWEEN_SUBJECTS && !groupIds.isEmpty()) {
            Map<Long, Integer> weights = new LinkedHashMap<>();
            for (Long groupId : groupIds) {
                weights.put(groupId, 1);
            }
            allocationService.configure(experimentId, new ConfigureAllocationRequest(
                    AllocationAlgorithm.SIMPLE, Math.max(template.participantCount(), 2), weights, null), supabaseId);
            allocationService.lock(experimentId, supabaseId);
        }

        experimentService.updateExperiment(experimentId,
                new UpdateExperimentRequest(null, null, null, null, null, ExperimentStatus.ACTIVE, null, null),
                supabaseId);

        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        TestScenario scenario = testScenarioRepository.save(
                new TestScenario(template.templateId(), template.templateVersion(), seed, experiment, owner));

        List<EnrollmentInfo> enrollments = new ArrayList<>();
        for (int i = 0; i < template.participantCount(); i++) {
            enrollments.add(enrollParticipant(template, experiment, scenario, groupIds, i));
        }

        if (template.designType() == DesignType.WITHIN_SUBJECTS) {
            // Sin ventanas de fase compartidas (WITHIN_SUBJECTS no lleva fechas -- ver el bucle
            // de arriba, sus fases de plantilla no traen offsets): cada participante tiene su
            // propia mini-linea temporal con timestamps crecientes, respetando SU orden
            // contrabalanceado. Nunca podria compartir una ventana de fase fija con otros
            // participantes, porque cada uno la recorre en un orden distinto.
            for (EnrollmentInfo enrollment : enrollments) {
                scheduleForOwnSequence(scenario, enrollment, builtPhases, rng, now, totalDripSeconds);
            }
        } else {
            schedulePhaseOuter(scenario, enrollments, builtPhases, isMixed, withinLevelCount, rng, now, roundSpanSeconds);
        }

        // No se reescriben fechas ni se finaliza aqui: el experimento se queda ACTIVE, "en
        // marcha". MockResponseDripService lo lleva a FINISHED automaticamente cuando ya no
        // queda ninguna fila PENDING de este escenario.
        return scenario;
    }

    private void scheduleForOwnSequence(TestScenario scenario, EnrollmentInfo enrollment, List<BuiltPhase> builtPhases,
                                         RandomGenerator rng, LocalDateTime now, long totalDripSeconds) {
        List<BuiltPhase> relevantPhases = builtPhases.stream()
                .filter(p -> p.groupId() == null || p.groupId().equals(enrollment.groupId()))
                .toList();

        String phaseSequence = enrollment.phaseSequence();
        if (phaseSequence != null && !phaseSequence.isBlank()) {
            List<Long> order = Arrays.stream(phaseSequence.split(","))
                    .map(String::trim).map(Long::parseLong).toList();
            Map<Long, BuiltPhase> byId = new HashMap<>();
            for (BuiltPhase p : relevantPhases) {
                byId.put(p.phaseId(), p);
            }
            relevantPhases = order.stream().map(byId::get).filter(Objects::nonNull).toList();
        }

        int totalSteps = relevantPhases.stream().mapToInt(p -> p.questions().size()).sum();
        if (totalSteps == 0) {
            return;
        }
        long stepSpanSeconds = Math.max(1, totalDripSeconds / totalSteps);
        long stepIndex = 0;
        for (BuiltPhase phase : relevantPhases) {
            for (BuiltQuestion bq : phase.questions()) {
                LocalDateTime scheduledAt = now.plusSeconds(stepSpanSeconds * stepIndex);
                scheduleOneResponse(scenario, enrollment.enrollmentId(), bq, enrollment.groupIndex(), -1, null,
                        rng, scheduledAt);
                stepIndex++;
            }
        }
    }

    private void schedulePhaseOuter(TestScenario scenario, List<EnrollmentInfo> enrollments, List<BuiltPhase> builtPhases,
                                     boolean isMixed, int withinLevelCount, RandomGenerator rng, LocalDateTime now,
                                     long roundSpanSeconds) {
        Map<Integer, List<BuiltPhase>> byRound = new TreeMap<>();
        for (BuiltPhase phase : builtPhases) {
            byRound.computeIfAbsent(phase.templatePhaseIndex(), k -> new ArrayList<>()).add(phase);
        }

        for (Map.Entry<Integer, List<BuiltPhase>> roundEntry : byRound.entrySet()) {
            // Misma formula que la ventana real de la fase (ver el bucle de creacion de fases en
            // buildWithDrip), para que el instante programado quede siempre dentro de esa ventana.
            LocalDateTime windowStart = now.plusSeconds(roundSpanSeconds * roundEntry.getKey() - 2);
            long jitterRange = Math.max(roundSpanSeconds - 1, 1);

            for (BuiltPhase phase : roundEntry.getValue()) {
                for (EnrollmentInfo enrollment : enrollments) {
                    if (phase.groupId() != null && !phase.groupId().equals(enrollment.groupId())) {
                        continue;
                    }
                    if (isMixed) {
                        for (int levelIndex = 0; levelIndex < withinLevelCount; levelIndex++) {
                            Long studyEventId = phase.studyEventIdByLevelIndex().get(levelIndex);
                            for (BuiltQuestion bq : phase.questions()) {
                                LocalDateTime scheduledAt = windowStart.plusSeconds((long) (rng.nextDouble() * jitterRange));
                                scheduleOneResponse(scenario, enrollment.enrollmentId(), bq, enrollment.groupIndex(),
                                        levelIndex, studyEventId, rng, scheduledAt);
                            }
                        }
                    } else {
                        for (BuiltQuestion bq : phase.questions()) {
                            LocalDateTime scheduledAt = windowStart.plusSeconds((long) (rng.nextDouble() * jitterRange));
                            scheduleOneResponse(scenario, enrollment.enrollmentId(), bq, enrollment.groupIndex(),
                                    -1, null, rng, scheduledAt);
                        }
                    }
                }
            }
        }
    }

    private void scheduleOneResponse(TestScenario scenario, Long enrollmentId, BuiltQuestion bq, int groupIndex,
                                      int conditionIndex, Long studyEventId, RandomGenerator rng,
                                      LocalDateTime scheduledAt) {
        ScenarioTemplate.ResponseProfile profile = resolveProfile(bq.template(), groupIndex, conditionIndex);
        if (profile == null) {
            return;
        }
        SubmitResponseRequest sample = new SubmitResponseRequest();
        applySample(sample, bq.template(), profile, rng);

        MockResponseSchedule row = new MockResponseSchedule();
        row.setTestScenario(scenario);
        row.setEnrollment(entityManager.getReference(Enrollment.class, enrollmentId));
        row.setQuestion(entityManager.getReference(Question.class, bq.dto().getId()));
        if (studyEventId != null) {
            row.setStudyEvent(entityManager.getReference(StudyEvent.class, studyEventId));
        }
        row.setScheduledAt(scheduledAt);
        row.setTextValue(sample.getTextValue());
        row.setNumericValue(sample.getNumericValue());
        row.setBooleanValue(sample.getBooleanValue());
        mockResponseScheduleRepository.save(row);
    }

    private void deleteScenarioData(TestScenario scenario) {
        List<Participant> mockParticipants = participantRepository.findByTestScenarioId(scenario.getId());
        // Borra el experimento primero: en cascada se lleva fases, grupos, inscripciones,
        // respuestas y (por FK "on delete cascade" de test_scenarios.experiment_id) la propia
        // fila de TestScenario. Los participantes/usuarios NO son hijos del experimento, así que
        // se borran aparte, y solo después de que ya no quede ninguna Enrollment que los referencie.
        experimentRepository.delete(scenario.getExperiment());
        for (Participant participant : mockParticipants) {
            User user = participant.getUser();
            if (!user.isSynthetic()) {
                throw new IllegalStateException(
                        "Guarda de seguridad: se intento borrar un usuario NO sintetico (" + user.getEmail()
                                + ") durante el reset del escenario " + scenario.getId());
            }
            participantRepository.delete(participant);
            userRepository.delete(user);
        }
    }

    // ---- Construcción -----------------------------------------------------------------------

    private record BuiltQuestion(QuestionDTO dto, ScenarioTemplate.QuestionTemplate template) {}

    private record BuiltPhase(Long phaseId, Long groupId, int templatePhaseIndex, List<BuiltQuestion> questions,
                               List<Long> studyEventIdByLevelIndex,
                               Integer startOffsetDays, Integer endOffsetDays) {}

    private record EnrollmentInfo(Long enrollmentId, Long groupId, int groupIndex, String phaseSequence) {}

    private TestScenario build(ScenarioTemplate template, User owner, long seed) {
        RandomGenerator rng = new MersenneTwister(seed);
        String supabaseId = owner.getSupabaseId();

        ExperimentDTO experimentDto = experimentService.createExperiment(
                new CreateExperimentRequest(template.title(), template.description(), template.designType(),
                        null, null, template.consentText(), template.debriefingText()),
                supabaseId);
        Long experimentId = experimentDto.getId();

        List<Long> groupIds = new ArrayList<>();
        boolean createsOwnGroups = template.groups() != null && template.designType() != DesignType.FACTORIAL;
        if (createsOwnGroups) {
            for (String groupName : template.groups()) {
                CreateGroupRequest groupReq = new CreateGroupRequest();
                groupReq.setName(groupName);
                groupIds.add(groupService.createGroup(experimentId, groupReq, supabaseId).getId());
            }
        }

        // BETWEEN_SUBJECTS exige que cada grupo tenga su propia fase (BetweenSubjectsRules): se
        // repite la estructura de fases una vez por grupo en vez de compartir una fase comun.
        boolean phasePerGroup = template.designType() == DesignType.BETWEEN_SUBJECTS && !groupIds.isEmpty();
        List<Long> groupsForPhaseCreation = phasePerGroup ? groupIds : Collections.singletonList(null);

        LocalDateTime now = LocalDateTime.now();
        List<BuiltPhase> builtPhases = new ArrayList<>();
        for (Long targetGroupId : groupsForPhaseCreation) {
            // Ventana provisional por RONDA (= indice de fase de la plantilla, compartido entre
            // las copias de la misma fase en distintos grupos -- pistas paralelas). Cada ronda
            // recibe una ventana real, corta y NO solapada con la siguiente: submitPhaseOuter
            // envia todas las respuestas de una ronda y solo entonces espera ROUND_INTERVAL_SECONDS
            // reales antes de pasar a la siguiente, así que el reloj real cae siempre dentro de la
            // ventana de la ronda que toca. Es la única forma honesta (sin mockear el reloj) de
            // tener fases con fechas reales que no se solapen entre sí en la base de datos y que,
            // aun así, esten "abiertas" en el instante exacto en que se responde cada una.
            int templatePhaseIndex = 0;
            for (ScenarioTemplate.PhaseTemplate phaseTemplate : template.phases()) {
                CreatePhaseRequest phaseReq = new CreatePhaseRequest();
                phaseReq.setName(phaseTemplate.name());
                phaseReq.setPhaseOrder(phaseTemplate.phaseOrder());
                phaseReq.setGroupId(targetGroupId);
                if (phaseTemplate.startOffsetDays() != null || phaseTemplate.endOffsetDays() != null) {
                    // Ronda 0 debe estar abierta YA (start <= "now" capturado antes de crear nada).
                    // Las siguientes se colocan detras, sin solaparse, solo para que la creacion sea
                    // valida: sus fechas reales las fija abrirRondaEnElRelojReal cuando la siembra
                    // llega a ellas, asi que no importa lo que tarde la ronda anterior.
                    LocalDateTime roundStart = now.plusSeconds(ROUND_WINDOW_SECONDS * templatePhaseIndex - 2);
                    phaseReq.setStartDate(roundStart);
                    phaseReq.setEndDate(roundStart.plusSeconds(ROUND_WINDOW_SECONDS - 1));
                }
                PhaseDTO phaseDto = phaseService.createPhase(experimentId, phaseReq, supabaseId);

                List<BuiltQuestion> builtQuestions = new ArrayList<>();
                for (ScenarioTemplate.QuestionTemplate qt : phaseTemplate.questions()) {
                    CreateQuestionRequest qr = new CreateQuestionRequest();
                    qr.setText(qt.text());
                    qr.setType(qt.type());
                    qr.setOptions(qt.options());
                    qr.setMinValue(qt.minValue());
                    qr.setMaxValue(qt.maxValue());
                    qr.setRequired(qt.required());
                    qr.setQuestionOrder(qt.questionOrder());
                    QuestionDTO questionDto = questionService.createQuestion(phaseDto.getId(), qr, supabaseId);
                    builtQuestions.add(new BuiltQuestion(questionDto, qt));
                }
                builtPhases.add(new BuiltPhase(phaseDto.getId(), targetGroupId, templatePhaseIndex, builtQuestions, null,
                        phaseTemplate.startOffsetDays(), phaseTemplate.endOffsetDays()));
                templatePhaseIndex++;
            }
        }

        // PhaseDTO.questionCount fuerza la carga (vacia) de Phase.questions justo al crear cada
        // fase, antes de que exista ninguna Question todavia. Esa coleccion se queda cacheada en
        // el contexto de persistencia de esta transaccion -- si no se limpia aqui, mas adelante
        // validateDesignTypeForActivation ve fases "sin preguntas" aunque ya existan en la BD.
        // En la app real esto nunca pasa porque cada peticion HTTP es su propia transaccion.
        entityManager.flush();
        entityManager.clear();

        boolean isMixed = template.designType() == DesignType.MIXED_SUBJECTS && template.mixed() != null;
        int withinLevelCount = 0;
        if (template.designType() == DesignType.FACTORIAL && template.factorial() != null) {
            groupIds = configureFactorial(template, experimentId, seed, supabaseId);
        }
        if (isMixed) {
            withinLevelCount = template.mixed().withinLevels().size();
            builtPhases = configureMixed(template, experimentId, seed, supabaseId, builtPhases);
        }

        // Solo BETWEEN_SUBJECTS usa AllocationService (asignacion automatica al inscribir, sin
        // grupo explicito). FACTORIAL asigna celda automaticamente via FactorialRules al
        // inscribir. MIXED_SUBJECTS no tiene asignacion automatica -- se reparte a mano en
        // enrollSyntheticParticipant.
        if (template.designType() == DesignType.BETWEEN_SUBJECTS && !groupIds.isEmpty()) {
            Map<Long, Integer> weights = new LinkedHashMap<>();
            for (Long groupId : groupIds) {
                weights.put(groupId, 1);
            }
            allocationService.configure(experimentId, new ConfigureAllocationRequest(
                    AllocationAlgorithm.SIMPLE, Math.max(template.participantCount(), 2), weights, null), supabaseId);
            allocationService.lock(experimentId, supabaseId);
        }

        experimentService.updateExperiment(experimentId,
                new UpdateExperimentRequest(null, null, null, null, null, ExperimentStatus.ACTIVE, null, null),
                supabaseId);

        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        TestScenario scenario = testScenarioRepository.save(
                new TestScenario(template.templateId(), template.templateVersion(), seed, experiment, owner));

        List<EnrollmentInfo> enrollments = new ArrayList<>();
        for (int i = 0; i < template.participantCount(); i++) {
            enrollments.add(enrollParticipant(template, experiment, scenario, groupIds, i));
        }

        if (template.designType() == DesignType.WITHIN_SUBJECTS) {
            // Contrabalanceo: cada participante tiene su propio orden de fases
            // (Enrollment.phaseSequence) -- no hay "ronda" comun posible, se procesa
            // participante a participante respetando SU secuencia.
            for (EnrollmentInfo enrollment : enrollments) {
                submitForOwnSequence(enrollment, builtPhases, rng);
            }
        } else {
            submitPhaseOuter(enrollments, builtPhases, isMixed, withinLevelCount, rng);
        }

        backdatePhaseDates(builtPhases, now);

        experimentService.finishExperiment(experimentId, supabaseId);
        return scenario;
    }

    private List<Long> configureFactorial(ScenarioTemplate template, Long experimentId, long seed, String supabaseId) {
        List<FactorialFactorRequest> factorReqs = template.factorial().factors().stream()
                .map(f -> new FactorialFactorRequest(f.name(), f.levels().stream()
                        .map(l -> new MixedFactorLevelRequest(l.name(), l.code())).toList()))
                .toList();
        FactorialDesignDTO dto = factorialDesignService.configure(
                experimentId, new ConfigureFactorialRequest(factorReqs, seed), supabaseId);
        return dto.cells().stream()
                .sorted(Comparator.comparing(FactorialCellDTO::cellOrder))
                .map(FactorialCellDTO::groupId)
                .toList();
    }

    private List<BuiltPhase> configureMixed(ScenarioTemplate template, Long experimentId, long seed,
                                             String supabaseId, List<BuiltPhase> builtPhases) {
        List<MixedFactorLevelRequest> withinLevelReqs = template.mixed().withinLevels().stream()
                .map(l -> new MixedFactorLevelRequest(l.name(), l.code())).toList();
        MixedDesignDTO dto = mixedDesignService.configure(experimentId, new ConfigureMixedDesignRequest(
                        template.mixed().betweenFactorName(), template.mixed().withinFactorName(),
                        withinLevelReqs, SequenceMethod.valueOf(template.mixed().sequenceMethod()), seed),
                supabaseId);

        List<String> levelCodesInOrder = template.mixed().withinLevels().stream()
                .map(ScenarioTemplate.LevelTemplate::code).toList();

        List<BuiltPhase> updated = new ArrayList<>();
        for (BuiltPhase phase : builtPhases) {
            Long[] studyEventIds = new Long[levelCodesInOrder.size()];
            for (StudyEventDTO event : dto.events()) {
                if (!event.phaseId().equals(phase.phaseId())) continue;
                int levelIndex = levelCodesInOrder.indexOf(event.conditionCode());
                if (levelIndex >= 0) {
                    studyEventIds[levelIndex] = event.id();
                }
            }
            updated.add(new BuiltPhase(phase.phaseId(), phase.groupId(), phase.templatePhaseIndex(), phase.questions(),
                    Arrays.asList(studyEventIds), phase.startOffsetDays(), phase.endOffsetDays()));
        }
        return updated;
    }

    private EnrollmentInfo enrollParticipant(ScenarioTemplate template, Experiment experiment, TestScenario scenario,
                                              List<Long> groupIds, int index) {
        String supabaseId = "test-participant-" + UUID.randomUUID();
        User mockUser = new User(supabaseId,
                "mock+" + template.templateId() + "-" + index + "@" + MOCK_EMAIL_DOMAIN, UserRole.PARTICIPANT);
        mockUser.setFirstName("Participante");
        mockUser.setLastName("Sintético " + (index + 1));
        mockUser.setSynthetic(true);
        mockUser = userRepository.save(mockUser);

        Participant participant = new Participant(mockUser);
        participant.setTestScenario(scenario);
        participant = participantRepository.save(participant);

        // syncFromLegacyEditor (llamado desde ExperimentService.createExperiment) ya publico una
        // version CURRENT de consentimiento a partir de template.consentText: hay que presentar
        // su id exacto o ConsentDocumentService.resolveForAcceptance rechaza la aceptacion.
        ConsentDocumentVersion currentConsent = consentDocumentService.findCurrentVersion(experiment.getId());
        Long consentVersionId = currentConsent != null ? currentConsent.getId() : null;

        // MIXED_SUBJECTS no tiene asignacion automatica de grupo (a diferencia de
        // BETWEEN_SUBJECTS/FACTORIAL): se reparte por round-robin para mantener los grupos
        // balanceados. BETWEEN_SUBJECTS/FACTORIAL se dejan en null a proposito -- lo asignan
        // AllocationService/FactorialRules al inscribir.
        Long requestedGroupId = null;
        if (template.designType() == DesignType.MIXED_SUBJECTS && !groupIds.isEmpty()) {
            requestedGroupId = groupIds.get(index % groupIds.size());
        }

        EnrollmentDTO enrollment = enrollmentService.createEnrollment(
                participant, experiment, EnrollmentStatus.ACTIVE, requestedGroupId, true, consentVersionId);

        int groupIndex = groupIds.isEmpty() ? -1 : groupIds.indexOf(enrollment.getGroupId());
        return new EnrollmentInfo(enrollment.getId(), enrollment.getGroupId(), groupIndex, enrollment.getPhaseSequence());
    }

    // WITHIN_SUBJECTS: cada participante responde en SU propio orden contrabalanceado
    // (Enrollment.phaseSequence), no en el orden de creacion de las fases.
    private void submitForOwnSequence(EnrollmentInfo enrollment, List<BuiltPhase> builtPhases, RandomGenerator rng) {
        List<BuiltPhase> relevantPhases = builtPhases.stream()
                .filter(p -> p.groupId() == null || p.groupId().equals(enrollment.groupId()))
                .toList();

        String phaseSequence = enrollment.phaseSequence();
        if (phaseSequence != null && !phaseSequence.isBlank()) {
            List<Long> order = Arrays.stream(phaseSequence.split(","))
                    .map(String::trim).map(Long::parseLong).toList();
            Map<Long, BuiltPhase> byId = new HashMap<>();
            for (BuiltPhase p : relevantPhases) {
                byId.put(p.phaseId(), p);
            }
            relevantPhases = order.stream().map(byId::get).filter(Objects::nonNull).toList();
        }

        for (BuiltPhase phase : relevantPhases) {
            for (BuiltQuestion bq : phase.questions()) {
                submitOneResponse(enrollment.enrollmentId(), bq, enrollment.groupIndex(), -1, null, rng);
            }
        }
    }

    // Resto de disenos: mismo orden de fases para todos los participantes (sin contrabalanceo),
    // asi que se puede procesar RONDA A RONDA (= indice de fase de la plantilla) en vez de
    // participante a participante -- necesario para que las fechas de fase puedan ser reales y
    // no solapadas (ver el comentario junto a ROUND_INTERVAL_SECONDS en la creacion de fases).
    private void submitPhaseOuter(List<EnrollmentInfo> enrollments, List<BuiltPhase> builtPhases,
                                   boolean isMixed, int withinLevelCount, RandomGenerator rng) {
        Map<Integer, List<BuiltPhase>> byRound = new TreeMap<>();
        for (BuiltPhase phase : builtPhases) {
            byRound.computeIfAbsent(phase.templatePhaseIndex(), k -> new ArrayList<>()).add(phase);
        }

        List<BuiltPhase> rondaAnterior = null;
        for (List<BuiltPhase> round : byRound.values()) {
            if (rondaAnterior != null) {
                abrirRondaEnElRelojReal(rondaAnterior, round);
            }
            rondaAnterior = round;

            for (BuiltPhase phase : round) {
                for (EnrollmentInfo enrollment : enrollments) {
                    if (phase.groupId() != null && !phase.groupId().equals(enrollment.groupId())) {
                        continue;
                    }
                    if (isMixed) {
                        for (int levelIndex = 0; levelIndex < withinLevelCount; levelIndex++) {
                            Long studyEventId = phase.studyEventIdByLevelIndex().get(levelIndex);
                            for (BuiltQuestion bq : phase.questions()) {
                                submitOneResponse(enrollment.enrollmentId(), bq, enrollment.groupIndex(),
                                        levelIndex, studyEventId, rng);
                            }
                        }
                    } else {
                        for (BuiltQuestion bq : phase.questions()) {
                            submitOneResponse(enrollment.enrollmentId(), bq, enrollment.groupIndex(), -1, null, rng);
                        }
                    }
                }
            }
        }
    }

    // Avanza de ronda sin depender de cuanto haya tardado la anterior: cierra las fases que se
    // acaban de responder y abre las siguientes aqui y ahora, sin solaparlas. Antes esto era un
    // Thread.sleep de ROUND_INTERVAL_SECONDS confiando en que la ronda hubiera cabido en su ventana
    // de 30s; cuando no cabia -- produccion, con la latencia de Supabase -- la fase ya estaba
    // cerrada al llegar la siguiente respuesta y la siembra moria con "Esta fase ya ha finalizado".
    // Las fechas definitivas las pone backdatePhaseDates al terminar; estas solo tienen que dejar
    // abierta la ronda que toca mientras se responde.
    private void abrirRondaEnElRelojReal(List<BuiltPhase> rondaAnterior, List<BuiltPhase> rondaActual) {
        LocalDateTime ahora = LocalDateTime.now();
        ajustarVentana(rondaAnterior, null, ahora.minusSeconds(2));
        ajustarVentana(rondaActual, ahora.minusSeconds(1), ahora.plusSeconds(ROUND_WINDOW_SECONDS));
    }

    private void ajustarVentana(List<BuiltPhase> ronda, LocalDateTime inicio, LocalDateTime fin) {
        for (BuiltPhase bp : ronda) {
            if (bp.startOffsetDays() == null && bp.endOffsetDays() == null) {
                continue;
            }
            Phase phase = phaseRepository.findById(bp.phaseId())
                    .orElseThrow(() -> new ResourceNotFoundException("Phase not found"));
            if (inicio != null) {
                phase.setStartDate(inicio);
            }
            phase.setEndDate(fin);
            phaseRepository.save(phase);
        }
    }

    private void submitOneResponse(Long enrollmentId, BuiltQuestion bq, int groupIndex, int conditionIndex,
                                    Long studyEventId, RandomGenerator rng) {
        ScenarioTemplate.ResponseProfile profile = resolveProfile(bq.template(), groupIndex, conditionIndex);
        if (profile == null) {
            return;
        }
        SubmitResponseRequest req = new SubmitResponseRequest();
        req.setQuestionId(bq.dto().getId());
        req.setStudyEventId(studyEventId);
        applySample(req, bq.template(), profile, rng);
        responseService.submitResponse(enrollmentId, req);
    }

    private ScenarioTemplate.ResponseProfile resolveProfile(ScenarioTemplate.QuestionTemplate qt,
                                                              int groupIndex, int conditionIndex) {
        if (qt.profileByGroupAndCondition() != null && groupIndex >= 0 && conditionIndex >= 0) {
            return qt.profileByGroupAndCondition().get(groupIndex).get(conditionIndex);
        }
        if (qt.profileByGroup() != null && groupIndex >= 0) {
            return qt.profileByGroup().get(groupIndex);
        }
        return qt.profile();
    }

    private void applySample(SubmitResponseRequest req, ScenarioTemplate.QuestionTemplate qt,
                              ScenarioTemplate.ResponseProfile profile, RandomGenerator rng) {
        switch (qt.type()) {
            case NUMBER, SCALE -> {
                double sd = profile.sd() != null && profile.sd() > 0 ? profile.sd() : 0.01;
                NormalDistribution dist = new NormalDistribution(rng, profile.mean(), sd);
                int min = qt.minValue() != null ? qt.minValue() : Integer.MIN_VALUE;
                int max = qt.maxValue() != null ? qt.maxValue() : Integer.MAX_VALUE;
                int rounded = (int) Math.round(dist.sample());
                req.setNumericValue(Math.max(min, Math.min(max, rounded)));
            }
            case BOOLEAN -> req.setBooleanValue(rng.nextDouble() < profile.probabilityTrue());
            case MULTIPLE_CHOICE -> req.setTextValue(pickWeighted(qt.options(), profile.weights(), rng));
            case TEXT -> {
                List<String> pool = profile.pool();
                req.setTextValue(pool.get(rng.nextInt(pool.size())));
            }
        }
    }

    private String pickWeighted(List<String> options, List<Double> weights, RandomGenerator rng) {
        double roll = rng.nextDouble();
        double cumulative = 0;
        for (int i = 0; i < weights.size(); i++) {
            cumulative += weights.get(i);
            if (roll <= cumulative) {
                return options.get(i);
            }
        }
        return options.get(options.size() - 1);
    }

    // Reescribe las fechas de fase a las historicas de la plantilla, ahora que todas las
    // respuestas ya se guardaron con la ventana provisional. Escritura directa por repositorio:
    // ver la nota de clase sobre por que no pasa por PhaseService.
    private void backdatePhaseDates(List<BuiltPhase> builtPhases, LocalDateTime now) {
        for (BuiltPhase bp : builtPhases) {
            if (bp.startOffsetDays() == null && bp.endOffsetDays() == null) {
                continue;
            }
            Phase phase = phaseRepository.findById(bp.phaseId())
                    .orElseThrow(() -> new ResourceNotFoundException("Phase not found"));
            if (bp.startOffsetDays() != null) {
                phase.setStartDate(now.plusDays(bp.startOffsetDays()));
            }
            if (bp.endOffsetDays() != null) {
                phase.setEndDate(now.plusDays(bp.endOffsetDays()));
            }
            phaseRepository.save(phase);
        }
    }
}
