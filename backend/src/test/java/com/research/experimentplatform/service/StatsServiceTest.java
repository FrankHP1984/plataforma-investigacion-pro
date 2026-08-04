package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.BaselineEquivalenceItemDTO;
import com.research.experimentplatform.dto.BaselineEquivalenceSummaryDTO;
import com.research.experimentplatform.dto.ComparisonResultDTO;
import com.research.experimentplatform.dto.ExperimentComparisonsDTO;
import com.research.experimentplatform.dto.ExperimentOverviewStatsDTO;
import com.research.experimentplatform.dto.ExperimentLongitudinalDTO;
import com.research.experimentplatform.dto.ExperimentQualitativeDTO;
import com.research.experimentplatform.dto.ExperimentReliabilityDTO;
import com.research.experimentplatform.dto.ExperimentRelationshipsDTO;
import com.research.experimentplatform.dto.ExperimentPowerDTO;
import com.research.experimentplatform.dto.ExperimentReportDTO;
import com.research.experimentplatform.dto.ExperimentMixedAnalysisDTO;
import com.research.experimentplatform.dto.LongitudinalQuestionDTO;
import com.research.experimentplatform.dto.PowerAnalysisItemDTO;
import com.research.experimentplatform.dto.QuestionOverviewStatsDTO;
import com.research.experimentplatform.dto.RelationshipResultDTO;
import com.research.experimentplatform.dto.ScaleItemStatDTO;
import com.research.experimentplatform.dto.ScaleReliabilityDTO;
import com.research.experimentplatform.dto.TextQuestionStatsDTO;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.DesignFactor;
import com.research.experimentplatform.model.FactorLevel;
import com.research.experimentplatform.model.StudyEvent;
import com.research.experimentplatform.model.MeasurementScale;
import com.research.experimentplatform.model.Participant;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.model.Question;
import com.research.experimentplatform.model.QuestionType;
import com.research.experimentplatform.model.Response;
import com.research.experimentplatform.model.ScaleItem;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.GroupRepository;
import com.research.experimentplatform.repository.MeasurementScaleRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StatsServiceTest {

    @Mock
    private ExperimentRepository experimentRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private GroupRepository groupRepository;
    @Mock
    private PhaseRepository phaseRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private ResponseRepository responseRepository;
    @Mock
    private OwnershipChecker ownershipChecker;
    @Mock
    private MeasurementScaleRepository measurementScaleRepository;

    private StatsService statsService;

    private Experiment experiment;
    private Phase phase;
    private User owner;

    @BeforeEach
    void setUp() {
        statsService = new StatsService(experimentRepository, enrollmentRepository, groupRepository,
                phaseRepository, questionRepository, responseRepository, ownershipChecker,
                measurementScaleRepository);

        owner = new User("supabase-owner", "owner@test.com", UserRole.RESEARCHER);
        owner.setId(1L);

        experiment = new Experiment();
        experiment.setId(1L);
        experiment.setOwner(owner);

        phase = new Phase("Fase única", 1, experiment);
        phase.setId(100L);
    }

    private Enrollment enrollmentWithGroup(Long id, Group group) {
        Participant participant = new Participant();
        Enrollment e = new Enrollment(participant, experiment, EnrollmentStatus.ACTIVE);
        e.setId(id);
        e.setGroup(group);
        return e;
    }

    private Response numericResponse(Enrollment enrollment, Question question, int value) {
        Response r = new Response(enrollment, question);
        r.setNumericValue(value);
        return r;
    }

    @Test
    void getExperimentOverviewStats_sinPermiso_lanzaForbidden() {
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "otro-usuario")).thenReturn(false);

        assertThrows(ForbiddenException.class, () ->
                statsService.getExperimentOverviewStats(1L, "otro-usuario"));
    }

    @Test
    void getExperimentOverviewStats_calculaDescriptivosNumericos() {
        Question escala = new Question("¿Cuánto te gusta?", QuestionType.SCALE, phase, 1);
        escala.setId(10L);

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);

        List<Response> responses = List.of(
                numericResponse(e1, escala, 2),
                numericResponse(e2, escala, 4),
                numericResponse(e3, escala, 6)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(e1, e2, e3));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(escala));

        ExperimentOverviewStatsDTO result = statsService.getExperimentOverviewStats(1L, "supabase-owner");

        assertEquals(1, result.questions().size());
        QuestionOverviewStatsDTO q = result.questions().get(0);
        assertEquals(3, q.overallNumeric().n());
        assertEquals(4.0, q.overallNumeric().mean());
        assertEquals(4.0, q.overallNumeric().median());
        // Media = 4, valores 2/4/6 -> DE poblacional muestral (n-1) = 2.0
        assertEquals(2.0, q.overallNumeric().stdDev());
        // n=3: hay asimetría calculable, no hay curtosis (necesita n>=4)
        assertNull(q.overallNumeric().kurtosis());
    }

    @Test
    void getExperimentOverviewStats_desglosaPorGrupo() {
        Group control = new Group("Control", null, null, experiment);
        control.setId(1L);
        Group tratamiento = new Group("Tratamiento", null, null, experiment);
        tratamiento.setId(2L);

        Question numero = new Question("Puntuación", QuestionType.NUMBER, phase, 1);
        numero.setId(20L);

        Enrollment eControl = enrollmentWithGroup(1L, control);
        Enrollment eTratamiento = enrollmentWithGroup(2L, tratamiento);

        List<Response> responses = List.of(
                numericResponse(eControl, numero, 3),
                numericResponse(eTratamiento, numero, 9)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(eControl, eTratamiento));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(numero));

        ExperimentOverviewStatsDTO result = statsService.getExperimentOverviewStats(1L, "supabase-owner");

        QuestionOverviewStatsDTO q = result.questions().get(0);
        assertEquals(3.0, q.numericByGroup().get("Control").mean());
        assertEquals(9.0, q.numericByGroup().get("Tratamiento").mean());
    }

    @Test
    void getExperimentOverviewStats_calculaFrecuenciasCategoricas() {
        Question opcion = new Question("¿Color favorito?", QuestionType.MULTIPLE_CHOICE, phase, 1);
        opcion.setId(30L);

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);

        Response r1 = new Response(e1, opcion);
        r1.setTextValue("Azul");
        Response r2 = new Response(e2, opcion);
        r2.setTextValue("Azul");
        Response r3 = new Response(e3, opcion);
        r3.setTextValue("Rojo");

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(e1, e2, e3));
        when(responseRepository.findByExperimentId(1L)).thenReturn(List.of(r1, r2, r3));
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(opcion));

        ExperimentOverviewStatsDTO result = statsService.getExperimentOverviewStats(1L, "supabase-owner");

        QuestionOverviewStatsDTO q = result.questions().get(0);
        assertEquals(2L, q.overallFrequencies().get("Azul"));
        assertEquals(1L, q.overallFrequencies().get("Rojo"));
    }

    @Test
    void getExperimentOverviewStats_calculaTasaDePasoDeAttentionCheck() {
        Question attentionCheck = new Question("Selecciona 'Rojo' para confirmar que lees",
                QuestionType.MULTIPLE_CHOICE, phase, 1);
        attentionCheck.setId(40L);
        attentionCheck.setAttentionCheck(true);
        attentionCheck.setExpectedAnswer("Rojo");

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);

        Response correcta = new Response(e1, attentionCheck);
        correcta.setTextValue("Rojo");
        Response incorrecta = new Response(e2, attentionCheck);
        incorrecta.setTextValue("Azul");

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(e1, e2));
        when(responseRepository.findByExperimentId(1L)).thenReturn(List.of(correcta, incorrecta));
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(attentionCheck));

        ExperimentOverviewStatsDTO result = statsService.getExperimentOverviewStats(1L, "supabase-owner");

        assertEquals(1, result.attentionChecks().totalAttentionCheckQuestions());
        assertEquals(2, result.attentionChecks().totalResponses());
        assertEquals(1, result.attentionChecks().totalCorrect());
        assertEquals(50.0, result.attentionChecks().overallPassRate());
    }

    @Test
    void getExperimentOverviewStats_calculaDatosFaltantes() {
        Question numero = new Question("Edad percibida", QuestionType.NUMBER, phase, 1);
        numero.setId(50L);

        // 5 inscritos, pero solo 3 respondieron esta pregunta -> 2 faltan (40%).
        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);
        Enrollment e4 = enrollmentWithGroup(4L, null);
        Enrollment e5 = enrollmentWithGroup(5L, null);

        List<Response> responses = List.of(
                numericResponse(e1, numero, 20),
                numericResponse(e2, numero, 22),
                numericResponse(e3, numero, 21)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(e1, e2, e3, e4, e5));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(numero));

        ExperimentOverviewStatsDTO result = statsService.getExperimentOverviewStats(1L, "supabase-owner");

        QuestionOverviewStatsDTO q = result.questions().get(0);
        assertEquals(3, q.responsesReceived());
        assertEquals(5, q.responsesExpected());
        assertEquals(2, q.missingCount());
        assertEquals(40.0, q.missingRate());
    }

    @Test
    void getExperimentOverviewStats_detectaOutliers() {
        Question numero = new Question("Tiempo de reacción (seg)", QuestionType.NUMBER, phase, 1);
        numero.setId(60L);

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);
        Enrollment e4 = enrollmentWithGroup(4L, null);
        Enrollment e5 = enrollmentWithGroup(5L, null);
        Enrollment e6 = enrollmentWithGroup(6L, null);

        // Grupo compacto 10-13 y un valor claramente atípico (90).
        List<Response> responses = List.of(
                numericResponse(e1, numero, 10),
                numericResponse(e2, numero, 12),
                numericResponse(e3, numero, 11),
                numericResponse(e4, numero, 13),
                numericResponse(e5, numero, 12),
                numericResponse(e6, numero, 90)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(e1, e2, e3, e4, e5, e6));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(numero));

        ExperimentOverviewStatsDTO result = statsService.getExperimentOverviewStats(1L, "supabase-owner");

        assertEquals(1, result.questions().get(0).overallNumeric().outlierCount());
    }

    @Test
    void getExperimentOverviewStats_equivalenciaLineaBase_noAplicaSinDosGrupos() {
        Question numero = new Question("Ansiedad basal", QuestionType.SCALE, phase, 1);
        numero.setId(70L);

        Enrollment e1 = enrollmentWithGroup(1L, null);
        List<Response> responses = List.of(numericResponse(e1, numero, 5));

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(e1));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(numero));

        ExperimentOverviewStatsDTO result = statsService.getExperimentOverviewStats(1L, "supabase-owner");

        BaselineEquivalenceSummaryDTO baseline = result.baselineEquivalence();
        assertEquals(false, baseline.applicable());
        assertNotNull(baseline.reason());
    }

    @Test
    void getExperimentOverviewStats_equivalenciaLineaBase_detectaDesequilibrio() {
        Group control = new Group("Control", null, null, experiment);
        control.setId(1L);
        Group tratamiento = new Group("Tratamiento", null, null, experiment);
        tratamiento.setId(2L);

        Question basal = new Question("Ansiedad basal", QuestionType.SCALE, phase, 1);
        basal.setId(80L);

        Enrollment eA1 = enrollmentWithGroup(1L, control);
        Enrollment eA2 = enrollmentWithGroup(2L, control);
        Enrollment eA3 = enrollmentWithGroup(3L, control);
        Enrollment eA4 = enrollmentWithGroup(4L, control);
        Enrollment eB1 = enrollmentWithGroup(5L, tratamiento);
        Enrollment eB2 = enrollmentWithGroup(6L, tratamiento);
        Enrollment eB3 = enrollmentWithGroup(7L, tratamiento);
        Enrollment eB4 = enrollmentWithGroup(8L, tratamiento);

        // Control ~2.5, Tratamiento ~9.5: desequilibrio claro entre grupos ya en la línea base.
        List<Response> responses = List.of(
                numericResponse(eA1, basal, 2), numericResponse(eA2, basal, 3),
                numericResponse(eA3, basal, 2), numericResponse(eA4, basal, 3),
                numericResponse(eB1, basal, 9), numericResponse(eB2, basal, 10),
                numericResponse(eB3, basal, 9), numericResponse(eB4, basal, 10)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L))
                .thenReturn(List.of(eA1, eA2, eA3, eA4, eB1, eB2, eB3, eB4));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(basal));

        ExperimentOverviewStatsDTO result = statsService.getExperimentOverviewStats(1L, "supabase-owner");

        BaselineEquivalenceSummaryDTO baseline = result.baselineEquivalence();
        assertEquals(true, baseline.applicable());
        assertEquals(1, baseline.comparisons().size());
        BaselineEquivalenceItemDTO item = baseline.comparisons().get(0);
        assertEquals(false, item.balanced());
    }

    // --- getExperimentComparisons (Fase 3) ---

    @Test
    void getExperimentComparisons_betweenSubjects_dosGrupos_tTestIndependiente() {
        experiment.setDesignType(DesignType.BETWEEN_SUBJECTS);

        Group control = new Group("Control", null, null, experiment);
        control.setId(1L);
        Group tratamiento = new Group("Tratamiento", null, null, experiment);
        tratamiento.setId(2L);

        Question dv = new Question("Puntuación de la escala", QuestionType.SCALE, phase, 1);
        dv.setId(90L);

        Enrollment eA1 = enrollmentWithGroup(1L, control);
        Enrollment eA2 = enrollmentWithGroup(2L, control);
        Enrollment eA3 = enrollmentWithGroup(3L, control);
        Enrollment eA4 = enrollmentWithGroup(4L, control);
        Enrollment eB1 = enrollmentWithGroup(5L, tratamiento);
        Enrollment eB2 = enrollmentWithGroup(6L, tratamiento);
        Enrollment eB3 = enrollmentWithGroup(7L, tratamiento);
        Enrollment eB4 = enrollmentWithGroup(8L, tratamiento);

        List<Response> responses = List.of(
                numericResponse(eA1, dv, 2), numericResponse(eA2, dv, 3),
                numericResponse(eA3, dv, 2), numericResponse(eA4, dv, 3),
                numericResponse(eB1, dv, 9), numericResponse(eB2, dv, 10),
                numericResponse(eB3, dv, 9), numericResponse(eB4, dv, 10)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L))
                .thenReturn(List.of(eA1, eA2, eA3, eA4, eB1, eB2, eB3, eB4));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(dv));

        ExperimentComparisonsDTO result = statsService.getExperimentComparisons(1L, "supabase-owner");

        assertEquals(true, result.applicable());
        assertEquals(1, result.comparisons().size());
        ComparisonResultDTO c = result.comparisons().get(0);
        assertEquals("INDEPENDENT_T_TEST", c.comparisonType());
        assertEquals("COHEN_D", c.effectSizeType());
        assertTrue(c.pValue() < 0.05);
        assertTrue(Math.abs(c.effectSize()) > 1.0);
        assertNotNull(c.tost());
        assertEquals(0.2, c.tost().bound());
        // La diferencia es enorme y unidireccional: no puede haber equivalencia práctica.
        assertEquals(false, c.tost().equivalent());
    }

    @Test
    void getExperimentComparisons_betweenSubjects_tresGrupos_oneWayAnova() {
        experiment.setDesignType(DesignType.BETWEEN_SUBJECTS);

        Group g1 = new Group("Grupo 1", null, null, experiment);
        g1.setId(1L);
        Group g2 = new Group("Grupo 2", null, null, experiment);
        g2.setId(2L);
        Group g3 = new Group("Grupo 3", null, null, experiment);
        g3.setId(3L);

        Question dv = new Question("Puntuación", QuestionType.NUMBER, phase, 1);
        dv.setId(91L);

        Enrollment e1 = enrollmentWithGroup(1L, g1);
        Enrollment e2 = enrollmentWithGroup(2L, g1);
        Enrollment e3 = enrollmentWithGroup(3L, g2);
        Enrollment e4 = enrollmentWithGroup(4L, g2);
        Enrollment e5 = enrollmentWithGroup(5L, g3);
        Enrollment e6 = enrollmentWithGroup(6L, g3);

        List<Response> responses = List.of(
                numericResponse(e1, dv, 1), numericResponse(e2, dv, 2),
                numericResponse(e3, dv, 5), numericResponse(e4, dv, 6),
                numericResponse(e5, dv, 9), numericResponse(e6, dv, 10)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(e1, e2, e3, e4, e5, e6));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(dv));

        ExperimentComparisonsDTO result = statsService.getExperimentComparisons(1L, "supabase-owner");

        assertEquals(true, result.applicable());
        ComparisonResultDTO c = result.comparisons().get(0);
        assertEquals("ONE_WAY_ANOVA", c.comparisonType());
        assertEquals("PARTIAL_ETA_SQUARED", c.effectSizeType());
        assertEquals(3, c.groupNames().size());
        assertTrue(c.pValue() < 0.05);
        assertNull(c.tost());
    }

    @Test
    void getExperimentComparisons_pretestPosttest_tTestPareado() {
        experiment.setDesignType(DesignType.PRETEST_POSTTEST);

        Phase postest = new Phase("Postest", 2, experiment);
        postest.setId(101L);

        Question preguntaPre = new Question("Ansiedad", QuestionType.NUMBER, phase, 1);
        preguntaPre.setId(92L);
        Question preguntaPost = new Question("Ansiedad", QuestionType.NUMBER, postest, 1);
        preguntaPost.setId(93L);

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);
        Enrollment e4 = enrollmentWithGroup(4L, null);

        // Diferencias [4,5,5,2]: deliberadamente no todas iguales (con varianza cero en las
        // diferencias, d de Cohen pareado queda indefinido/0 y rompería la aserción de más abajo).
        List<Response> responses = List.of(
                numericResponse(e1, preguntaPre, 2), numericResponse(e2, preguntaPre, 3),
                numericResponse(e3, preguntaPre, 4), numericResponse(e4, preguntaPre, 5),
                numericResponse(e1, preguntaPost, 6), numericResponse(e2, preguntaPost, 8),
                numericResponse(e3, preguntaPost, 9), numericResponse(e4, preguntaPost, 7)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(e1, e2, e3, e4));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase, postest));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(preguntaPre));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(101L)).thenReturn(List.of(preguntaPost));

        ExperimentComparisonsDTO result = statsService.getExperimentComparisons(1L, "supabase-owner");

        assertEquals(true, result.applicable());
        ComparisonResultDTO c = result.comparisons().get(0);
        assertEquals("PAIRED_T_TEST", c.comparisonType());
        assertTrue(c.pValue() < 0.05);
        assertTrue(c.effectSize() > 0);
        assertNotNull(c.tost());
    }

    @Test
    void getExperimentComparisons_pretestPosttest_varianzaCeroEnDiferencias_noProduceValorAbsurdo() {
        // Caso límite real detectado al inspeccionar datos sembrados de prueba: si la diferencia
        // post-pre es EXACTAMENTE la misma para todos los participantes, la SD de las
        // diferencias es 0. El t/d clásicos (media / SD) divergen a +-infinito; antes de la
        // corrección, round2(Infinity) los convertía en Long.MAX_VALUE/100 (9.22...e16) y el
        // tamaño del efecto se fijaba en 0 (justo lo contrario de la realidad: el efecto es
        // máximo). Ahora deben quedar en null en vez de un número sin sentido, con p en su
        // límite correcto (0, porque sí hay una diferencia real y sistemática).
        experiment.setDesignType(DesignType.PRETEST_POSTTEST);

        Phase postest = new Phase("Postest", 2, experiment);
        postest.setId(101L);

        Question preguntaPre = new Question("Ansiedad", QuestionType.NUMBER, phase, 1);
        preguntaPre.setId(92L);
        Question preguntaPost = new Question("Ansiedad", QuestionType.NUMBER, postest, 1);
        preguntaPost.setId(93L);

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);
        Enrollment e4 = enrollmentWithGroup(4L, null);

        // Diferencias [-3,-3,-3,-3]: exactamente constantes -> SD de las diferencias = 0.
        List<Response> responses = List.of(
                numericResponse(e1, preguntaPre, 7), numericResponse(e2, preguntaPre, 8),
                numericResponse(e3, preguntaPre, 6), numericResponse(e4, preguntaPre, 7),
                numericResponse(e1, preguntaPost, 4), numericResponse(e2, preguntaPost, 5),
                numericResponse(e3, preguntaPost, 3), numericResponse(e4, preguntaPost, 4)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(e1, e2, e3, e4));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase, postest));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(preguntaPre));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(101L)).thenReturn(List.of(preguntaPost));

        ExperimentComparisonsDTO result = statsService.getExperimentComparisons(1L, "supabase-owner");

        assertEquals(true, result.applicable());
        ComparisonResultDTO c = result.comparisons().get(0);
        assertEquals("PAIRED_T_TEST", c.comparisonType());
        assertNull(c.testStatistic());
        assertEquals(0.0, c.pValue());
        assertNull(c.effectSize());
        assertNull(c.effectSizeCiLower());
        assertNull(c.effectSizeCiUpper());
    }

    @Test
    void getExperimentComparisons_crossSectional_noAplica() {
        experiment.setDesignType(DesignType.CROSS_SECTIONAL);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);

        ExperimentComparisonsDTO result = statsService.getExperimentComparisons(1L, "supabase-owner");

        assertEquals(false, result.applicable());
        assertNotNull(result.reason());
    }

    @Test
    void getExperimentComparisons_withinSubjects_tresCondiciones_noAplicaTodavia() {
        experiment.setDesignType(DesignType.WITHIN_SUBJECTS);

        Phase fase2 = new Phase("Condición 2", 2, experiment);
        fase2.setId(102L);
        Phase fase3 = new Phase("Condición 3", 3, experiment);
        fase3.setId(103L);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of());
        when(responseRepository.findByExperimentId(1L)).thenReturn(List.of());
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase, fase2, fase3));

        ExperimentComparisonsDTO result = statsService.getExperimentComparisons(1L, "supabase-owner");

        assertEquals(false, result.applicable());
        assertNotNull(result.reason());
    }

    // --- getExperimentReliability (Fase 4) ---

    @Test
    void getExperimentReliability_sinEscalasDefinidas_noAplica() {
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(measurementScaleRepository.findByExperimentId(1L)).thenReturn(List.of());

        ExperimentReliabilityDTO result = statsService.getExperimentReliability(1L, "supabase-owner");

        assertEquals(false, result.applicable());
        assertNotNull(result.reason());
    }

    @Test
    void getExperimentReliability_sinPermiso_lanzaForbidden() {
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "otro-usuario")).thenReturn(false);

        assertThrows(ForbiddenException.class, () ->
                statsService.getExperimentReliability(1L, "otro-usuario"));
    }

    @Test
    void getExperimentReliability_calculaAlfaDeCronbach_conItemInvertido() {
        // 3 ítems que, tras invertir el tercero (redactado en sentido contrario), miden
        // exactamente lo mismo -> escala perfectamente consistente: alfa debe salir 1.0 y la
        // correlación ítem-total de cada ítem debe ser 1.0.
        Question item1 = new Question("Me siento satisfecho", QuestionType.SCALE, phase, 1);
        item1.setId(201L);
        Question item2 = new Question("Estoy contento con el resultado", QuestionType.SCALE, phase, 2);
        item2.setId(202L);
        Question item3 = new Question("No disfruto de esto", QuestionType.SCALE, phase, 3);
        item3.setId(203L);
        item3.setMinValue(1);
        item3.setMaxValue(5);

        MeasurementScale scale = new MeasurementScale("Satisfacción", experiment);
        scale.setId(500L);
        scale.getItems().add(new ScaleItem(scale, item1, false, 1));
        scale.getItems().add(new ScaleItem(scale, item2, false, 2));
        scale.getItems().add(new ScaleItem(scale, item3, true, 3));

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);
        Enrollment e4 = enrollmentWithGroup(4L, null);

        // item1 e item2: 4,3,5,2. item3 (bruto, invertido): 2,3,1,4 -> tras invertir (1+5-valor):
        // 4,3,5,2. Las tres columnas quedan idénticas tras el escalado.
        when(responseRepository.findByQuestionId(201L)).thenReturn(List.of(
                numericResponse(e1, item1, 4), numericResponse(e2, item1, 3),
                numericResponse(e3, item1, 5), numericResponse(e4, item1, 2)));
        when(responseRepository.findByQuestionId(202L)).thenReturn(List.of(
                numericResponse(e1, item2, 4), numericResponse(e2, item2, 3),
                numericResponse(e3, item2, 5), numericResponse(e4, item2, 2)));
        when(responseRepository.findByQuestionId(203L)).thenReturn(List.of(
                numericResponse(e1, item3, 2), numericResponse(e2, item3, 3),
                numericResponse(e3, item3, 1), numericResponse(e4, item3, 4)));

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(measurementScaleRepository.findByExperimentId(1L)).thenReturn(List.of(scale));

        ExperimentReliabilityDTO result = statsService.getExperimentReliability(1L, "supabase-owner");

        assertEquals(true, result.applicable());
        assertEquals(1, result.scales().size());
        ScaleReliabilityDTO scaleResult = result.scales().get(0);
        assertEquals(500L, scaleResult.scaleId());
        assertEquals(3, scaleResult.itemCount());
        assertEquals(4, scaleResult.n());
        assertEquals(1.0, scaleResult.cronbachAlpha());
        assertEquals(3.5, scaleResult.compositeScore().mean());

        for (ScaleItemStatDTO itemStat : scaleResult.items()) {
            assertEquals(1.0, itemStat.itemTotalCorrelation());
        }
        // El tercer ítem (id 203) es el marcado como invertido.
        assertTrue(scaleResult.items().stream()
                .filter(i -> i.questionId().equals(203L))
                .findFirst().orElseThrow().reversed());
    }

    @Test
    void getExperimentReliability_datosIncompletos_excluyeParticipante() {
        // e2 no respondió el segundo ítem -> solo e1 y e3 cuentan para n.
        Question item1 = new Question("Ítem 1", QuestionType.SCALE, phase, 1);
        item1.setId(210L);
        Question item2 = new Question("Ítem 2", QuestionType.SCALE, phase, 2);
        item2.setId(211L);

        MeasurementScale scale = new MeasurementScale("Escala parcial", experiment);
        scale.setId(501L);
        scale.getItems().add(new ScaleItem(scale, item1, false, 1));
        scale.getItems().add(new ScaleItem(scale, item2, false, 2));

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);

        when(responseRepository.findByQuestionId(210L)).thenReturn(List.of(
                numericResponse(e1, item1, 3), numericResponse(e2, item1, 4), numericResponse(e3, item1, 5)));
        when(responseRepository.findByQuestionId(211L)).thenReturn(List.of(
                numericResponse(e1, item2, 3), numericResponse(e3, item2, 5)));

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(measurementScaleRepository.findByExperimentId(1L)).thenReturn(List.of(scale));

        ExperimentReliabilityDTO result = statsService.getExperimentReliability(1L, "supabase-owner");

        ScaleReliabilityDTO scaleResult = result.scales().get(0);
        assertEquals(2, scaleResult.n());
    }

    // --- getExperimentRelationships (Fase 5) ---

    @Test
    void getExperimentRelationships_sinPermiso_lanzaForbidden() {
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "otro-usuario")).thenReturn(false);

        assertThrows(ForbiddenException.class, () ->
                statsService.getExperimentRelationships(1L, "otro-usuario"));
    }

    @Test
    void getExperimentRelationships_menosDeDosPreguntasNumericas_noAplica() {
        Question texto = new Question("Comentario libre", QuestionType.TEXT, phase, 1);
        texto.setId(300L);
        Question numero = new Question("Edad", QuestionType.NUMBER, phase, 2);
        numero.setId(301L);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(responseRepository.findByExperimentId(1L)).thenReturn(List.of());
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(texto, numero));

        ExperimentRelationshipsDTO result = statsService.getExperimentRelationships(1L, "supabase-owner");

        assertEquals(false, result.applicable());
        assertNotNull(result.reason());
    }

    @Test
    void getExperimentRelationships_correlacionPerfecta_calculaRYRegresion() {
        Question edad = new Question("Edad", QuestionType.NUMBER, phase, 1);
        edad.setId(310L);
        Question ingresos = new Question("Ingresos (miles)", QuestionType.NUMBER, phase, 2);
        ingresos.setId(311L);

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);
        Enrollment e4 = enrollmentWithGroup(4L, null);

        // ingresos = 2 * edad exactamente -> r = 1.0, pendiente = 2.0, intercepto = 0.0.
        List<Response> responses = List.of(
                numericResponse(e1, edad, 1), numericResponse(e2, edad, 2),
                numericResponse(e3, edad, 3), numericResponse(e4, edad, 4),
                numericResponse(e1, ingresos, 2), numericResponse(e2, ingresos, 4),
                numericResponse(e3, ingresos, 6), numericResponse(e4, ingresos, 8)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(edad, ingresos));

        ExperimentRelationshipsDTO result = statsService.getExperimentRelationships(1L, "supabase-owner");

        assertEquals(true, result.applicable());
        assertEquals(1, result.relationships().size());
        RelationshipResultDTO rel = result.relationships().get(0);
        assertEquals(4, rel.n());
        assertEquals(1.0, rel.r());
        assertNull(rel.pValue());
        assertEquals(2.0, rel.slope());
        assertEquals(0.0, rel.intercept());
        assertEquals(1.0, rel.rSquared());
    }

    @Test
    void getExperimentRelationships_datosInsuficientesEnElUnicoPar_noAplica() {
        Question a = new Question("Variable A", QuestionType.NUMBER, phase, 1);
        a.setId(320L);
        Question b = new Question("Variable B", QuestionType.NUMBER, phase, 2);
        b.setId(321L);

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);

        // Solo 3 inscripciones con respuesta en ambas preguntas: por debajo del mínimo de 4 pares.
        List<Response> responses = List.of(
                numericResponse(e1, a, 1), numericResponse(e2, a, 2), numericResponse(e3, a, 3),
                numericResponse(e1, b, 2), numericResponse(e2, b, 4), numericResponse(e3, b, 6)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(a, b));

        ExperimentRelationshipsDTO result = statsService.getExperimentRelationships(1L, "supabase-owner");

        assertEquals(false, result.applicable());
        assertNotNull(result.reason());
    }

    // --- getExperimentQualitative (Fase 6) ---

    @Test
    void getExperimentQualitative_sinPermiso_lanzaForbidden() {
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "otro-usuario")).thenReturn(false);

        assertThrows(ForbiddenException.class, () ->
                statsService.getExperimentQualitative(1L, "otro-usuario"));
    }

    @Test
    void getExperimentQualitative_sinPreguntasDeTexto_noAplica() {
        Question numero = new Question("Edad", QuestionType.NUMBER, phase, 1);
        numero.setId(400L);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(responseRepository.findByExperimentId(1L)).thenReturn(List.of());
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(numero));

        ExperimentQualitativeDTO result = statsService.getExperimentQualitative(1L, "supabase-owner");

        assertEquals(false, result.applicable());
        assertNotNull(result.reason());
    }

    @Test
    void getExperimentQualitative_calculaFrecuenciaDePalabras() {
        Question comentario = new Question("¿Algún comentario?", QuestionType.TEXT, phase, 1);
        comentario.setId(410L);

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);

        Response r1 = new Response(e1, comentario);
        r1.setTextValue("El producto es muy bueno y rápido");
        Response r2 = new Response(e2, comentario);
        r2.setTextValue("El servicio es muy bueno");
        Response r3 = new Response(e3, comentario);
        r3.setTextValue("Bueno pero podría mejorar");

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(responseRepository.findByExperimentId(1L)).thenReturn(List.of(r1, r2, r3));
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(comentario));

        ExperimentQualitativeDTO result = statsService.getExperimentQualitative(1L, "supabase-owner");

        assertEquals(true, result.applicable());
        assertEquals(1, result.questions().size());
        TextQuestionStatsDTO q = result.questions().get(0);
        assertEquals(3, q.responseCount());
        assertEquals(2.67, q.avgWordCount());
        assertEquals("bueno", q.topWords().get(0).word());
        assertEquals(3, q.topWords().get(0).count());
    }

    // --- getExperimentLongitudinal (Fase 7) ---

    @Test
    void getExperimentLongitudinal_sinPermiso_lanzaForbidden() {
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "otro-usuario")).thenReturn(false);

        assertThrows(ForbiddenException.class, () ->
                statsService.getExperimentLongitudinal(1L, "otro-usuario"));
    }

    @Test
    void getExperimentLongitudinal_noEsLongitudinal_noAplica() {
        experiment.setDesignType(DesignType.CROSS_SECTIONAL);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);

        ExperimentLongitudinalDTO result = statsService.getExperimentLongitudinal(1L, "supabase-owner");

        assertEquals(false, result.applicable());
        assertNotNull(result.reason());
    }

    @Test
    void getExperimentLongitudinal_calculaSerieYTendenciaCreciente() {
        experiment.setDesignType(DesignType.LONGITUDINAL);

        Phase fase2 = new Phase("Oleada 2", 2, experiment);
        fase2.setId(101L);
        Phase fase3 = new Phase("Oleada 3", 3, experiment);
        fase3.setId(102L);

        Question q1 = new Question("Ansiedad", QuestionType.NUMBER, phase, 1);
        q1.setId(500L);
        Question q2 = new Question("Ansiedad", QuestionType.NUMBER, fase2, 1);
        q2.setId(501L);
        Question q3 = new Question("Ansiedad", QuestionType.NUMBER, fase3, 1);
        q3.setId(502L);

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);
        Enrollment e4 = enrollmentWithGroup(4L, null);

        List<Response> responses = List.of(
                numericResponse(e1, q1, 1), numericResponse(e2, q1, 2),
                numericResponse(e3, q1, 3), numericResponse(e4, q1, 2),
                numericResponse(e1, q2, 3), numericResponse(e2, q2, 4),
                numericResponse(e3, q2, 5), numericResponse(e4, q2, 4),
                numericResponse(e1, q3, 5), numericResponse(e2, q3, 6),
                numericResponse(e3, q3, 7), numericResponse(e4, q3, 6)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase, fase2, fase3));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(q1));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(101L)).thenReturn(List.of(q2));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(102L)).thenReturn(List.of(q3));

        ExperimentLongitudinalDTO result = statsService.getExperimentLongitudinal(1L, "supabase-owner");

        assertEquals(true, result.applicable());
        assertEquals(1, result.questions().size());
        LongitudinalQuestionDTO q = result.questions().get(0);
        assertEquals(3, q.timepoints().size());
        assertEquals(2.0, q.timepoints().get(0).summary().mean());
        assertEquals(4.0, q.timepoints().get(1).summary().mean());
        assertEquals(6.0, q.timepoints().get(2).summary().mean());
        assertNotNull(q.trendSlope());
        assertTrue(q.trendSlope() > 1.0);
        assertTrue(q.trendPValue() < 0.05);
    }

    @Test
    void getExperimentLongitudinal_sinPreguntaComunEnTodasLasFases_noAplica() {
        experiment.setDesignType(DesignType.LONGITUDINAL);

        Phase fase2 = new Phase("Oleada 2", 2, experiment);
        fase2.setId(101L);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase, fase2));
        when(responseRepository.findByExperimentId(1L)).thenReturn(List.of());
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of());
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(101L)).thenReturn(List.of());

        ExperimentLongitudinalDTO result = statsService.getExperimentLongitudinal(1L, "supabase-owner");

        assertEquals(false, result.applicable());
        assertNotNull(result.reason());
    }

    // --- getExperimentPower (Fase 8) ---

    @Test
    void getExperimentPower_comparacionesNoAplicables_noAplica() {
        experiment.setDesignType(DesignType.CROSS_SECTIONAL);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);

        ExperimentPowerDTO result = statsService.getExperimentPower(1L, "supabase-owner");

        assertEquals(false, result.applicable());
        assertNotNull(result.reason());
    }

    @Test
    void getExperimentPower_efectoEnorme_recomiendaMuestraPequenaYNoSubpotenciado() {
        experiment.setDesignType(DesignType.BETWEEN_SUBJECTS);

        Group control = new Group("Control", null, null, experiment);
        control.setId(1L);
        Group tratamiento = new Group("Tratamiento", null, null, experiment);
        tratamiento.setId(2L);

        Question dv = new Question("Puntuación de la escala", QuestionType.SCALE, phase, 1);
        dv.setId(90L);

        Enrollment eA1 = enrollmentWithGroup(1L, control);
        Enrollment eA2 = enrollmentWithGroup(2L, control);
        Enrollment eA3 = enrollmentWithGroup(3L, control);
        Enrollment eA4 = enrollmentWithGroup(4L, control);
        Enrollment eB1 = enrollmentWithGroup(5L, tratamiento);
        Enrollment eB2 = enrollmentWithGroup(6L, tratamiento);
        Enrollment eB3 = enrollmentWithGroup(7L, tratamiento);
        Enrollment eB4 = enrollmentWithGroup(8L, tratamiento);

        // Mismo dataset que el t-test independiente de Fase 3: efecto enorme (d ≈ -12), por lo que
        // el tamaño recomendado sale por debajo del actual -> no subpotenciado.
        List<Response> responses = List.of(
                numericResponse(eA1, dv, 2), numericResponse(eA2, dv, 3),
                numericResponse(eA3, dv, 2), numericResponse(eA4, dv, 3),
                numericResponse(eB1, dv, 9), numericResponse(eB2, dv, 10),
                numericResponse(eB3, dv, 9), numericResponse(eB4, dv, 10)
        );

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L))
                .thenReturn(List.of(eA1, eA2, eA3, eA4, eB1, eB2, eB3, eB4));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(dv));

        ExperimentPowerDTO result = statsService.getExperimentPower(1L, "supabase-owner");

        assertEquals(true, result.applicable());
        assertEquals(1, result.items().size());
        PowerAnalysisItemDTO item = result.items().get(0);
        assertEquals("INDEPENDENT_T_TEST", item.comparisonType());
        assertEquals(4, item.currentN());
        assertTrue(item.recommendedN() < 1.0);
        assertEquals(false, item.underpowered());
    }

    // --- getExperimentReport (Fase 9) ---

    @Test
    void getExperimentReport_sinPermiso_lanzaForbidden() {
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "otro-usuario")).thenReturn(false);

        assertThrows(ForbiddenException.class, () ->
                statsService.getExperimentReport(1L, "otro-usuario"));
    }

    @Test
    void getExperimentComparisons_betweenSubjectsAgrupaFasesPorMeasurementKey() {
        experiment.setDesignType(DesignType.BETWEEN_SUBJECTS);
        Group control = new Group("Control", null, null, experiment);
        control.setId(1L);
        Group intervention = new Group("Intervencion", null, null, experiment);
        intervention.setId(2L);
        Phase controlPost = new Phase("Post control", 2, experiment);
        controlPost.setId(110L);
        controlPost.setGroup(control);
        controlPost.setMeasurementKey("POST");
        Phase interventionPost = new Phase("Post intervencion", 2, experiment);
        interventionPost.setId(120L);
        interventionPost.setGroup(intervention);
        interventionPost.setMeasurementKey("POST");
        Question qControl = new Question("Resultado", QuestionType.SCALE, controlPost, 1);
        qControl.setId(210L);
        Question qIntervention = new Question("Resultado", QuestionType.SCALE, interventionPost, 1);
        qIntervention.setId(220L);
        Enrollment c1 = enrollmentWithGroup(1L, control);
        Enrollment c2 = enrollmentWithGroup(2L, control);
        Enrollment i1 = enrollmentWithGroup(3L, intervention);
        Enrollment i2 = enrollmentWithGroup(4L, intervention);
        List<Response> responses = List.of(
                numericResponse(c1, qControl, 2), numericResponse(c2, qControl, 3),
                numericResponse(i1, qIntervention, 7), numericResponse(i2, qIntervention, 8));

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(c1, c2, i1, i2));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L))
                .thenReturn(List.of(controlPost, interventionPost));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(110L)).thenReturn(List.of(qControl));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(120L)).thenReturn(List.of(qIntervention));

        ExperimentComparisonsDTO result = statsService.getExperimentComparisons(1L, "supabase-owner");

        assertTrue(result.applicable());
        assertEquals(1, result.comparisons().size());
        assertEquals("POST", result.comparisons().get(0).measurementKey());
        assertEquals(List.of("Control", "Intervencion"), result.comparisons().get(0).groupNames());
    }

    @Test
    void getMixedAnalysis_calculaCeldasYDiferenciaDeDiferencias() {
        experiment.setDesignType(DesignType.MIXED_SUBJECTS);
        phase.setMeasurementKey("POST");
        Group control = new Group("Control", null, null, experiment); control.setId(1L);
        Group treatment = new Group("Tratamiento", null, null, experiment); treatment.setId(2L);
        DesignFactor factor = new DesignFactor(); factor.setId(10L);
        FactorLevel a = new FactorLevel(); a.setId(11L); a.setFactor(factor); a.setCode("A"); a.setName("A"); a.setLevelOrder(1);
        FactorLevel b = new FactorLevel(); b.setId(12L); b.setFactor(factor); b.setCode("B"); b.setName("B"); b.setLevelOrder(2);
        StudyEvent eventA = new StudyEvent(); eventA.setId(21L); eventA.setExperiment(experiment); eventA.setPhase(phase); eventA.setWithinLevel(a);
        StudyEvent eventB = new StudyEvent(); eventB.setId(22L); eventB.setExperiment(experiment); eventB.setPhase(phase); eventB.setWithinLevel(b);
        Question question = new Question("Resultado", QuestionType.SCALE, phase, 1); question.setId(30L);
        Enrollment c1 = enrollmentWithGroup(1L, control);
        Enrollment c2 = enrollmentWithGroup(2L, control);
        Enrollment t1 = enrollmentWithGroup(3L, treatment);
        Enrollment t2 = enrollmentWithGroup(4L, treatment);
        Response ca = numericResponse(c1, question, 1); ca.setStudyEvent(eventA);
        Response cb = numericResponse(c2, question, 3); cb.setStudyEvent(eventB);
        Response ta = numericResponse(t1, question, 2); ta.setStudyEvent(eventA);
        Response tb = numericResponse(t2, question, 8); tb.setStudyEvent(eventB);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(responseRepository.findByExperimentId(1L)).thenReturn(List.of(ca, cb, ta, tb));

        ExperimentMixedAnalysisDTO result = statsService.getMixedAnalysis(1L, "supabase-owner");

        assertTrue(result.applicable());
        assertEquals(4, result.cells().size());
        assertEquals(4.0, result.interactions().get(0).differenceInDifferences());
    }

    @Test
    void getExperimentReport_generaLasCincoSeccionesConLoYaCalculado() {
        experiment.setDesignType(DesignType.CROSS_SECTIONAL);
        experiment.setTitle("Estudio de prueba");

        Question escala = new Question("¿Cuánto te gusta?", QuestionType.SCALE, phase, 1);
        escala.setId(10L);

        Enrollment e1 = enrollmentWithGroup(1L, null);
        Enrollment e2 = enrollmentWithGroup(2L, null);
        Enrollment e3 = enrollmentWithGroup(3L, null);

        List<Response> responses = List.of(
                numericResponse(e1, escala, 2), numericResponse(e2, escala, 4), numericResponse(e3, escala, 6));

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(e1, e2, e3));
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(phase));
        when(questionRepository.findByPhaseIdOrderByQuestionOrderAsc(100L)).thenReturn(List.of(escala));

        ExperimentReportDTO result = statsService.getExperimentReport(1L, "supabase-owner");

        assertEquals("Estudio de prueba", result.experimentTitle());
        assertNotNull(result.generatedAt());
        assertEquals(5, result.sections().size());
        assertEquals("Descriptivos", result.sections().get(0).title());
        assertTrue(result.sections().get(0).lines().get(0).contains("M = 4.0"));
        assertEquals("Comparaciones", result.sections().get(1).title());
        assertEquals("Fiabilidad", result.sections().get(2).title());
        assertEquals("Relaciones entre variables", result.sections().get(3).title());
        assertEquals("Potencia estadística", result.sections().get(4).title());
    }
}
