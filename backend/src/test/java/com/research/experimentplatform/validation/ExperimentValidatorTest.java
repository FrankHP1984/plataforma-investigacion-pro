package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.model.Question;
import com.research.experimentplatform.model.QuestionType;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.GroupRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.validation.designtype.BetweenSubjectsRules;
import com.research.experimentplatform.validation.designtype.CrossSectionalRules;
import com.research.experimentplatform.validation.designtype.DesignTypeRulesRegistry;
import com.research.experimentplatform.validation.designtype.LongitudinalRules;
import com.research.experimentplatform.validation.designtype.PretestPosttestRules;
import com.research.experimentplatform.validation.designtype.WithinSubjectsRules;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExperimentValidatorTest {

    @Mock
    private PhaseRepository phaseRepository;
    @Mock
    private GroupRepository groupRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private ResponseRepository responseRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;

    private ExperimentValidator experimentValidator;

    private DateRangeValidator dateRangeValidator;
    private StatusTransitionValidator statusTransitionValidator;

    @BeforeEach
    void setUp() {
        dateRangeValidator = new DateRangeValidator();
        statusTransitionValidator = new StatusTransitionValidator();
        DesignTypeRulesRegistry registry = new DesignTypeRulesRegistry(List.of(
                new CrossSectionalRules(),
                new PretestPosttestRules(phaseRepository, questionRepository, responseRepository),
                new LongitudinalRules(),
                new WithinSubjectsRules(phaseRepository, questionRepository, responseRepository, enrollmentRepository),
                new BetweenSubjectsRules(groupRepository)
        ));
        experimentValidator = new ExperimentValidator(phaseRepository, groupRepository,
                dateRangeValidator, statusTransitionValidator, registry);
    }

    private static Phase faseConPregunta(Long id, Integer orden, LocalDateTime startDate) {
        Phase fase = new Phase();
        fase.setId(id);
        fase.setName("Fase " + id);
        fase.setPhaseOrder(orden);
        fase.setStartDate(startDate);
        fase.getQuestions().add(new Question("¿Pregunta?", QuestionType.TEXT, fase, 1));
        return fase;
    }

    private static Experiment experimentoConDiseno(DesignType type) {
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        experiment.setDesignType(type);
        return experiment;
    }

    // --- validateExperimentDates ---

    @Test
    void validateExperimentDates_finAntesDeInicio_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateExperimentDates(
                        LocalDateTime.now(), LocalDateTime.now().minusDays(1)));
    }

    @Test
    void validateExperimentDates_finEnElPasado_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateExperimentDates(
                        LocalDateTime.now().minusDays(10), LocalDateTime.now().minusDays(1)));
    }

    @Test
    void validateExperimentDates_fechasValidas_noLanza() {
        assertDoesNotThrow(() ->
                experimentValidator.validateExperimentDates(
                        LocalDateTime.now(), LocalDateTime.now().plusDays(10)));
    }

    @Test
    void validateStartDateNotInPast_inicioEnElPasado_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateStartDateNotInPast(LocalDateTime.now().minusDays(1)));
    }

    @Test
    void validateStartDateNotInPast_inicioEnElFuturo_noLanza() {
        assertDoesNotThrow(() ->
                experimentValidator.validateStartDateNotInPast(LocalDateTime.now().plusDays(1)));
    }

    @Test
    void validateStartDateNotInPast_nulo_noLanza() {
        assertDoesNotThrow(() -> experimentValidator.validateStartDateNotInPast(null));
    }

    // --- validatePhasesWithinRange ---

    @Test
    void validatePhasesWithinRange_faseQuedaFueraPorReducirElFin_lanzaBadRequest() {
        Phase fase = new Phase();
        fase.setName("Fase tardía");
        fase.setStartDate(LocalDateTime.now());
        fase.setEndDate(LocalDateTime.now().plusDays(20));
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(fase));

        assertThrows(BadRequestException.class, () ->
                experimentValidator.validatePhasesWithinRange(1L, null, LocalDateTime.now().plusDays(10)));
    }

    @Test
    void validatePhasesWithinRange_faseQuedaFueraPorAdelantarElInicio_lanzaBadRequest() {
        Phase fase = new Phase();
        fase.setName("Fase temprana");
        fase.setStartDate(LocalDateTime.now());
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(fase));

        assertThrows(BadRequestException.class, () ->
                experimentValidator.validatePhasesWithinRange(1L, LocalDateTime.now().plusDays(5), null));
    }

    @Test
    void validatePhasesWithinRange_fasesDentroDelNuevoRango_noLanza() {
        Phase fase = new Phase();
        fase.setName("Fase ok");
        fase.setStartDate(LocalDateTime.now().plusDays(2));
        fase.setEndDate(LocalDateTime.now().plusDays(5));
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(fase));

        assertDoesNotThrow(() -> experimentValidator.validatePhasesWithinRange(
                1L, LocalDateTime.now(), LocalDateTime.now().plusDays(10)));
    }

    @Test
    void validatePhasesWithinRange_sinNuevasFechas_noLanza() {
        Phase fase = new Phase();
        fase.setName("Fase cualquiera");
        fase.setStartDate(LocalDateTime.now().minusDays(100));
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(fase));

        assertDoesNotThrow(() -> experimentValidator.validatePhasesWithinRange(1L, null, null));
    }

    // --- validateStatusTransition ---

    @Test
    void validateStatusTransition_draftAActive_noLanza() {
        assertDoesNotThrow(() ->
                experimentValidator.validateStatusTransition(ExperimentStatus.DRAFT, ExperimentStatus.ACTIVE));
    }

    @Test
    void validateStatusTransition_draftAFinished_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateStatusTransition(ExperimentStatus.DRAFT, ExperimentStatus.FINISHED));
    }

    @Test
    void validateStatusTransition_activeADraft_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateStatusTransition(ExperimentStatus.ACTIVE, ExperimentStatus.DRAFT));
    }

    @Test
    void validateStatusTransition_finishedAActive_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateStatusTransition(ExperimentStatus.FINISHED, ExperimentStatus.ACTIVE));
    }

    // --- validateStructureEditable ---

    @Test
    void validateStructureEditable_draft_noLanza() {
        Experiment experiment = new Experiment();
        experiment.setStatus(ExperimentStatus.DRAFT);

        assertDoesNotThrow(() -> experimentValidator.validateStructureEditable(experiment));
    }

    @Test
    void validateStructureEditable_active_lanzaBadRequest() {
        Experiment experiment = new Experiment();
        experiment.setStatus(ExperimentStatus.ACTIVE);

        assertThrows(BadRequestException.class, () -> experimentValidator.validateStructureEditable(experiment));
    }

    @Test
    void validateStructureEditable_finished_lanzaBadRequest() {
        Experiment experiment = new Experiment();
        experiment.setStatus(ExperimentStatus.FINISHED);

        assertThrows(BadRequestException.class, () -> experimentValidator.validateStructureEditable(experiment));
    }

    // --- validateDesignTypeForActivation: cantidad de fases/grupos por DesignType ---

    @Test
    void validateDesignTypeForActivation_crossSectional_conUnaFase_noLanza() {
        Experiment experiment = experimentoConDiseno(DesignType.CROSS_SECTIONAL);
        Phase fase = faseConPregunta(1L, 1, null);
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(fase));

        assertDoesNotThrow(() -> experimentValidator.validateDesignTypeForActivation(experiment));
    }

    @Test
    void validateDesignTypeForActivation_crossSectional_conDosFases_lanzaBadRequest() {
        Experiment experiment = experimentoConDiseno(DesignType.CROSS_SECTIONAL);
        when(phaseRepository.findByExperimentId(1L)).thenReturn(
                List.of(faseConPregunta(1L, 1, null), faseConPregunta(2L, 2, null)));

        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateDesignTypeForActivation(experiment));
    }

    @Test
    void validateDesignTypeForActivation_pretestPosttest_requiereExactamenteDosFases() {
        Experiment experiment = experimentoConDiseno(DesignType.PRETEST_POSTTEST);
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(faseConPregunta(1L, 1, null)));

        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateDesignTypeForActivation(experiment));
    }

    @Test
    void validateDesignTypeForActivation_longitudinal_sinFechaEnTodasLasFases_lanzaBadRequest() {
        Experiment experiment = experimentoConDiseno(DesignType.LONGITUDINAL);
        Phase fase1 = faseConPregunta(1L, 1, LocalDateTime.now());
        Phase fase2 = faseConPregunta(2L, 2, null);
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(fase1, fase2));

        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateDesignTypeForActivation(experiment));
    }

    @Test
    void validateDesignTypeForActivation_withinSubjects_unaSolaFase_lanzaBadRequest() {
        Experiment experiment = experimentoConDiseno(DesignType.WITHIN_SUBJECTS);
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(faseConPregunta(1L, 1, null)));

        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateDesignTypeForActivation(experiment));
    }

    @Test
    void validateDesignTypeForActivation_betweenSubjects_unSoloGrupo_lanzaBadRequest() {
        Experiment experiment = experimentoConDiseno(DesignType.BETWEEN_SUBJECTS);
        when(phaseRepository.findByExperimentId(1L)).thenReturn(
                List.of(faseConPregunta(1L, 1, null), faseConPregunta(2L, 2, null)));
        when(groupRepository.findByExperimentId(1L)).thenReturn(List.of(new Group()));

        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateDesignTypeForActivation(experiment));
    }

    @Test
    void validateDesignTypeForActivation_withinSubjects_ordenCronologicoInconsistente_noLanza() {
        // El orden cronológico no aplica a WITHIN_SUBJECTS: el orden real lo da el contrabalanceo
        // por participante, no el calendario.
        Experiment experiment = experimentoConDiseno(DesignType.WITHIN_SUBJECTS);
        Phase fase1 = faseConPregunta(1L, 1, LocalDateTime.now());
        Phase fase2 = faseConPregunta(2L, 2, LocalDateTime.now().minusDays(5));
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(fase1, fase2));

        assertDoesNotThrow(() -> experimentValidator.validateDesignTypeForActivation(experiment));
    }

    @Test
    void validateDesignTypeForActivation_betweenSubjects_fasesParalelasDeGruposDistintos_noLanza() {
        // Las fases de distinto grupo son pistas paralelas: pueden coincidir o desordenarse en
        // fecha sin que sea un error real.
        Experiment experiment = experimentoConDiseno(DesignType.BETWEEN_SUBJECTS);
        Group grupoA = new Group(); grupoA.setId(1L);
        Group grupoB = new Group(); grupoB.setId(2L);

        Phase faseGrupoA = faseConPregunta(1L, 1, LocalDateTime.now());
        faseGrupoA.setGroup(grupoA);
        Phase faseGrupoB = faseConPregunta(2L, 2, LocalDateTime.now().minusDays(5));
        faseGrupoB.setGroup(grupoB);

        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(faseGrupoA, faseGrupoB));
        when(groupRepository.findByExperimentId(1L)).thenReturn(List.of(grupoA, grupoB));

        assertDoesNotThrow(() -> experimentValidator.validateDesignTypeForActivation(experiment));
    }

    // --- Reglas metodológicas nuevas (punto débil identificado) ---

    @Test
    void validateDesignTypeForActivation_faseSinPreguntas_lanzaBadRequest() {
        Experiment experiment = experimentoConDiseno(DesignType.PRETEST_POSTTEST);
        Phase faseSinPreguntas = new Phase();
        faseSinPreguntas.setId(1L);
        faseSinPreguntas.setName("Pretest");
        faseSinPreguntas.setPhaseOrder(1);
        Phase faseConPreguntas = faseConPregunta(2L, 2, null);
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(faseSinPreguntas, faseConPreguntas));

        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateDesignTypeForActivation(experiment));
    }

    @Test
    void validateDesignTypeForActivation_ordenCronologicoInconsistente_lanzaBadRequest() {
        Experiment experiment = experimentoConDiseno(DesignType.LONGITUDINAL);
        // La fase con orden 2 tiene una fecha anterior a la fase con orden 1: rompe la secuencia.
        Phase fase1 = faseConPregunta(1L, 1, LocalDateTime.now());
        Phase fase2 = faseConPregunta(2L, 2, LocalDateTime.now().minusDays(5));
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(fase1, fase2));

        assertThrows(BadRequestException.class, () ->
                experimentValidator.validateDesignTypeForActivation(experiment));
    }

    @Test
    void validateDesignTypeForActivation_ordenCronologicoConsistente_noLanza() {
        Experiment experiment = experimentoConDiseno(DesignType.LONGITUDINAL);
        Phase fase1 = faseConPregunta(1L, 1, LocalDateTime.now().minusDays(10));
        Phase fase2 = faseConPregunta(2L, 2, LocalDateTime.now().minusDays(5));
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(fase1, fase2));

        assertDoesNotThrow(() -> experimentValidator.validateDesignTypeForActivation(experiment));
    }
}
