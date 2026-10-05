package com.research.experimentplatform.service.testing;

import com.research.experimentplatform.dto.SubmitResponseRequest;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.MockResponseSchedule;
import com.research.experimentplatform.model.MockResponseScheduleStatus;
import com.research.experimentplatform.model.TestScenario;
import com.research.experimentplatform.repository.MockResponseScheduleRepository;
import com.research.experimentplatform.repository.TestScenarioRepository;
import com.research.experimentplatform.service.ExperimentService;
import com.research.experimentplatform.service.ResponseService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.research.experimentplatform.config.AppEnvironment;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Motor de goteo del Banco de Pruebas (Fase 3, ver PLAN_BANCO_DE_PRUEBAS.md). Cada tick busca las
 * filas de mock_response_schedule ya vencidas y las envía de verdad vía ResponseService, en el
 * orden en que vencieron -- así, para WITHIN_SUBJECTS, los pasos de un mismo participante llegan
 * en el orden que ya se les asignó al programarlos (ver TestScenarioService.scheduleForOwnSequence),
 * sin necesitar ninguna comprobación extra aquí. Cuando un escenario se queda sin filas PENDING,
 * su experimento pasa a FINISHED automáticamente.
 *
 * Desactivado por defecto ("testing.drip.enabled=false"): activarlo es una decisión explícita,
 * no algo que se encienda solo al desplegar. Y en produccion no actua nunca (ver AppEnvironment),
 * aunque esa propiedad se active por error: el Banco de Pruebas vive en staging.
 */
@Service
public class MockResponseDripService {

    private static final Logger log = LoggerFactory.getLogger(MockResponseDripService.class);

    // Reintentos antes de dar una fila por perdida (FAILED). Existe para que un fallo permanente
    // -- inscripcion retirada, pregunta borrada, validacion que esa respuesta nunca va a pasar --
    // no se reintente en cada tick para siempre ni impida que el experimento llegue a FINISHED.
    // Se deja en 3 para tolerar fallos transitorios (bloqueo, corte de red) sin insistir de mas.
    static final int MAX_ATTEMPTS = 3;

    private final MockResponseScheduleRepository scheduleRepository;
    private final TestScenarioRepository testScenarioRepository;
    private final ResponseService responseService;
    private final ExperimentService experimentService;
    private final AppEnvironment appEnvironment;

    @Value("${testing.drip.enabled:false}")
    private boolean dripEnabled;

    public MockResponseDripService(MockResponseScheduleRepository scheduleRepository,
                                    TestScenarioRepository testScenarioRepository,
                                    ResponseService responseService,
                                    ExperimentService experimentService,
                                    AppEnvironment appEnvironment) {
        this.scheduleRepository = scheduleRepository;
        this.testScenarioRepository = testScenarioRepository;
        this.responseService = responseService;
        this.experimentService = experimentService;
        this.appEnvironment = appEnvironment;
    }

    @Scheduled(fixedDelayString = "${testing.drip.interval-ms:60000}")
    public void tick() {
        if (!dripEnabled || !appEnvironment.isTestBenchEnabled()) {
            return;
        }
        int injected = runDueRows();
        if (injected > 0) {
            log.info("Goteo del Banco de Pruebas: {} respuestas inyectadas", injected);
        }
    }

    // Separado de tick() para que forzar_tick_scheduler (herramienta MCP) pueda invocarlo
    // directamente sin esperar al intervalo del @Scheduled, y sin depender de testing.drip.enabled.
    @Transactional
    public int runDueRows() {
        return process(scheduleRepository.findDue(LocalDateTime.now()));
    }

    // Variante para forzar_tick_scheduler: solo toca los escenarios del TESTER que la invoca. El
    // barrido global de runDueRows() queda reservado al @Scheduled, que no actua en nombre de nadie.
    @Transactional
    public int runDueRowsForOwner(Long ownerId) {
        return process(scheduleRepository.findDueByOwner(LocalDateTime.now(), ownerId));
    }

    private int process(List<MockResponseSchedule> due) {
        Set<Long> touchedScenarioIds = new LinkedHashSet<>();
        int injectedCount = 0;
        for (MockResponseSchedule row : due) {
            SubmitResponseRequest req = new SubmitResponseRequest();
            req.setQuestionId(row.getQuestion().getId());
            if (row.getStudyEvent() != null) {
                req.setStudyEventId(row.getStudyEvent().getId());
            }
            req.setTextValue(row.getTextValue());
            req.setNumericValue(row.getNumericValue());
            req.setBooleanValue(row.getBooleanValue());
            // El escenario se marca como tocado pase lo que pase: si la fila acaba en FAILED tambien
            // hay que reevaluar si el experimento ya puede finalizar, o se quedaria ACTIVE para siempre.
            touchedScenarioIds.add(row.getTestScenario().getId());
            try {
                responseService.submitResponse(row.getEnrollment().getId(), req);
                row.setStatus(MockResponseScheduleStatus.INJECTED);
                scheduleRepository.save(row);
                injectedCount++;
            } catch (RuntimeException e) {
                row.setAttempts(row.getAttempts() + 1);
                if (row.getAttempts() >= MAX_ATTEMPTS) {
                    row.setStatus(MockResponseScheduleStatus.FAILED);
                    log.error("Respuesta programada {} descartada tras {} intentos fallidos: {}",
                            row.getId(), row.getAttempts(), e.getMessage());
                } else {
                    log.warn("No se pudo inyectar la respuesta programada {} (intento {}/{}): {}",
                            row.getId(), row.getAttempts(), MAX_ATTEMPTS, e.getMessage());
                }
                scheduleRepository.save(row);
            }
        }
        for (Long scenarioId : touchedScenarioIds) {
            finishIfComplete(scenarioId);
        }
        return injectedCount;
    }

    private void finishIfComplete(Long scenarioId) {
        long pending = scheduleRepository.countByTestScenarioIdAndStatus(scenarioId, MockResponseScheduleStatus.PENDING);
        if (pending > 0) {
            return;
        }
        TestScenario scenario = testScenarioRepository.findById(scenarioId).orElse(null);
        if (scenario == null) {
            return;
        }
        Experiment experiment = scenario.getExperiment();
        if (experiment.getStatus() == ExperimentStatus.ACTIVE) {
            experimentService.finishExperiment(experiment.getId(), scenario.getOwner().getSupabaseId());
        }
    }
}
