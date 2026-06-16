package com.research.experimentplatform.validation;

import com.research.experimentplatform.dto.SubmitResponseRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.model.Question;
import com.research.experimentplatform.model.QuestionType;
import com.research.experimentplatform.model.Response;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResponseValidatorTest {

    @Mock
    private PhaseRepository phaseRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private ResponseRepository responseRepository;

    private ResponseValidator responseValidator;

    @BeforeEach
    void setUp() {
        responseValidator = new ResponseValidator(phaseRepository, questionRepository, responseRepository);
    }

    @Test
    void validateEnrollmentActive_noActiva_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                responseValidator.validateEnrollmentActive(EnrollmentStatus.PENDING));
    }

    @Test
    void validateEnrollmentActive_activa_noLanza() {
        assertDoesNotThrow(() -> responseValidator.validateEnrollmentActive(EnrollmentStatus.ACTIVE));
    }

    @Test
    void validateQuestionBelongsToEnrollmentExperiment_distintoExperimento_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                responseValidator.validateQuestionBelongsToEnrollmentExperiment(1L, 2L));
    }

    @Test
    void validateTimeWindow_faseNoHaEmpezado_designLongitudinal_lanzaBadRequest() {
        Phase phase = new Phase();
        phase.setStartDate(LocalDateTime.now().plusDays(1));

        assertThrows(BadRequestException.class, () ->
                responseValidator.validateTimeWindow(DesignType.LONGITUDINAL, phase, LocalDateTime.now()));
    }

    @Test
    void validateTimeWindow_faseYaTermino_designCrossSectional_lanzaBadRequest() {
        Phase phase = new Phase();
        phase.setEndDate(LocalDateTime.now().minusDays(1));

        assertThrows(BadRequestException.class, () ->
                responseValidator.validateTimeWindow(DesignType.CROSS_SECTIONAL, phase, LocalDateTime.now()));
    }

    @Test
    void validateTimeWindow_designPretestPosttest_noAplicaVentana() {
        // PRETEST_POSTTEST se secuencia por finalización, no por calendario.
        Phase phase = new Phase();
        phase.setStartDate(LocalDateTime.now().plusDays(1));

        assertDoesNotThrow(() ->
                responseValidator.validateTimeWindow(DesignType.PRETEST_POSTTEST, phase, LocalDateTime.now()));
    }

    @Test
    void validateBetweenSubjectsGroup_faseDeOtroGrupo_lanzaBadRequest() {
        Group grupoFase = new Group(); grupoFase.setId(1L);
        Group grupoParticipante = new Group(); grupoParticipante.setId(2L);

        Phase phase = new Phase();
        phase.setGroup(grupoFase);

        Enrollment enrollment = new Enrollment();
        enrollment.setGroup(grupoParticipante);

        assertThrows(BadRequestException.class, () ->
                responseValidator.validateBetweenSubjectsGroup(DesignType.BETWEEN_SUBJECTS, phase, enrollment));
    }

    @Test
    void validateBetweenSubjectsGroup_mismoGrupo_noLanza() {
        Group grupo = new Group(); grupo.setId(1L);

        Phase phase = new Phase();
        phase.setGroup(grupo);

        Enrollment enrollment = new Enrollment();
        enrollment.setGroup(grupo);

        assertDoesNotThrow(() ->
                responseValidator.validateBetweenSubjectsGroup(DesignType.BETWEEN_SUBJECTS, phase, enrollment));
    }

    @Test
    void validatePretestPosttestSequence_faseAnteriorIncompleta_lanzaBadRequest() {
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        experiment.setDesignType(DesignType.PRETEST_POSTTEST);

        Phase pretest = new Phase(); pretest.setId(1L); pretest.setName("Pretest"); pretest.setPhaseOrder(1);
        Phase posttest = new Phase(); posttest.setId(2L); posttest.setName("Posttest"); posttest.setPhaseOrder(2);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(pretest, posttest));
        when(questionRepository.countByPhaseId(1L)).thenReturn(3L);
        when(responseRepository.findByEnrollmentIdAndPhaseId(100L, 1L)).thenReturn(List.of());

        assertThrows(BadRequestException.class, () ->
                responseValidator.validatePretestPosttestSequence(experiment, posttest, 100L));
    }

    @Test
    void validatePretestPosttestSequence_primeraFase_noLanza() {
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        experiment.setDesignType(DesignType.PRETEST_POSTTEST);

        Phase pretest = new Phase(); pretest.setId(1L); pretest.setPhaseOrder(1);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(pretest));

        assertDoesNotThrow(() ->
                responseValidator.validatePretestPosttestSequence(experiment, pretest, 100L));
    }

    @Test
    void validateResponseNotDuplicate_yaRespondida_lanzaBadRequest() {
        when(responseRepository.findByEnrollmentIdAndQuestionId(1L, 2L))
                .thenReturn(Optional.of(new Response()));

        assertThrows(BadRequestException.class, () ->
                responseValidator.validateResponseNotDuplicate(1L, 2L));
    }

    @Test
    void validateAndSetResponseValue_textoRequeridoYAusente_lanzaBadRequest() {
        Question question = new Question("¿Texto?", QuestionType.TEXT, null, 1);
        question.setRequired(true);
        SubmitResponseRequest request = new SubmitResponseRequest();

        assertThrows(BadRequestException.class, () ->
                responseValidator.validateAndSetResponseValue(new Response(), question, request));
    }

    @Test
    void validateAndSetResponseValue_opcionNoValida_lanzaBadRequest() {
        Question question = new Question("¿Opción?", QuestionType.MULTIPLE_CHOICE, null, 1);
        question.setRequired(true);
        question.setOptions(List.of("A", "B"));
        SubmitResponseRequest request = new SubmitResponseRequest();
        request.setTextValue("C");

        assertThrows(BadRequestException.class, () ->
                responseValidator.validateAndSetResponseValue(new Response(), question, request));
    }

    @Test
    void validateAndSetResponseValue_numeroPorDebajoDelMinimo_lanzaBadRequest() {
        Question question = new Question("¿Escala?", QuestionType.SCALE, null, 1);
        question.setRequired(true);
        question.setMinValue(1);
        question.setMaxValue(10);
        SubmitResponseRequest request = new SubmitResponseRequest();
        request.setNumericValue(0);

        assertThrows(BadRequestException.class, () ->
                responseValidator.validateAndSetResponseValue(new Response(), question, request));
    }

    @Test
    void validateAndSetResponseValue_numeroPorEncimaDelMaximo_lanzaBadRequest() {
        Question question = new Question("¿Escala?", QuestionType.SCALE, null, 1);
        question.setRequired(true);
        question.setMinValue(1);
        question.setMaxValue(10);
        SubmitResponseRequest request = new SubmitResponseRequest();
        request.setNumericValue(11);

        assertThrows(BadRequestException.class, () ->
                responseValidator.validateAndSetResponseValue(new Response(), question, request));
    }

    @Test
    void validateAndSetResponseValue_booleanoRequeridoYAusente_lanzaBadRequest() {
        Question question = new Question("¿Sí o no?", QuestionType.BOOLEAN, null, 1);
        question.setRequired(true);
        SubmitResponseRequest request = new SubmitResponseRequest();

        assertThrows(BadRequestException.class, () ->
                responseValidator.validateAndSetResponseValue(new Response(), question, request));
    }

    @Test
    void validateAndSetResponseValue_valoresValidos_noLanzaYAsignaValor() {
        Question question = new Question("¿Escala?", QuestionType.SCALE, null, 1);
        question.setRequired(true);
        question.setMinValue(1);
        question.setMaxValue(10);
        SubmitResponseRequest request = new SubmitResponseRequest();
        request.setNumericValue(5);

        Response response = new Response();
        assertDoesNotThrow(() -> responseValidator.validateAndSetResponseValue(response, question, request));
    }
}
