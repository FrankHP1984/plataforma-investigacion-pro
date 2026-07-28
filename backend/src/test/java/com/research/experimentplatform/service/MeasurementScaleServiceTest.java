package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CreateMeasurementScaleRequest;
import com.research.experimentplatform.dto.MeasurementScaleDTO;
import com.research.experimentplatform.dto.ScaleItemRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.MeasurementScale;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.model.Question;
import com.research.experimentplatform.model.QuestionType;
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
import com.research.experimentplatform.validation.DateRangeValidator;
import com.research.experimentplatform.validation.ExperimentValidator;
import com.research.experimentplatform.validation.StatusTransitionValidator;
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

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MeasurementScaleServiceTest {

    @Mock
    private MeasurementScaleRepository measurementScaleRepository;
    @Mock
    private ExperimentRepository experimentRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private OwnershipChecker ownershipChecker;
    @Mock
    private GroupRepository groupRepository;
    @Mock
    private PhaseRepository phaseRepository;
    @Mock
    private ResponseRepository responseRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;

    // ExperimentValidator se construye real (no mockeado), igual que en ExperimentServiceTest, para
    // seguir verificando el comportamiento end-to-end de validateStructureEditable.
    private MeasurementScaleService measurementScaleService;

    private User owner;
    private Experiment experiment;
    private Phase phase;

    @BeforeEach
    void setUp() {
        owner = new User("supabase-owner", "owner@test.com", UserRole.RESEARCHER);
        owner.setId(1L);

        experiment = new Experiment();
        experiment.setId(1L);
        experiment.setOwner(owner);
        experiment.setStatus(ExperimentStatus.DRAFT);

        phase = new Phase("Fase única", 1, experiment);
        phase.setId(100L);

        DesignTypeRulesRegistry registry = new DesignTypeRulesRegistry(List.of(
                new CrossSectionalRules(),
                new PretestPosttestRules(phaseRepository, questionRepository, responseRepository),
                new LongitudinalRules(),
                new WithinSubjectsRules(phaseRepository, questionRepository, responseRepository, enrollmentRepository),
                new BetweenSubjectsRules(groupRepository)
        ));
        ExperimentValidator experimentValidator = new ExperimentValidator(
                phaseRepository, groupRepository, new DateRangeValidator(), new StatusTransitionValidator(), registry);

        measurementScaleService = new MeasurementScaleService(measurementScaleRepository, experimentRepository,
                questionRepository, ownershipChecker, experimentValidator);
    }

    private Question scaleQuestion(Long id, Phase p) {
        Question q = new Question("¿Cuánto?", QuestionType.SCALE, p, 1);
        q.setId(id);
        return q;
    }

    private CreateMeasurementScaleRequest requestWith(Long... questionIds) {
        CreateMeasurementScaleRequest request = new CreateMeasurementScaleRequest();
        request.setName("Escala de prueba");
        request.setItems(List.of(questionIds).stream().map(id -> {
            ScaleItemRequest item = new ScaleItemRequest();
            item.setQuestionId(id);
            item.setReversed(false);
            return item;
        }).toList());
        return request;
    }

    @Test
    void createScale_sinPermiso_lanzaForbidden() {
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "otro-usuario")).thenReturn(false);

        assertThrows(ForbiddenException.class, () ->
                measurementScaleService.createScale(1L, requestWith(10L, 11L), "otro-usuario"));
    }

    @Test
    void createScale_experimentoNoEsDraft_lanzaBadRequest() {
        experiment.setStatus(ExperimentStatus.ACTIVE);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);

        assertThrows(BadRequestException.class, () ->
                measurementScaleService.createScale(1L, requestWith(10L, 11L), "supabase-owner"));
    }

    @Test
    void createScale_menosDeDosItems_lanzaBadRequest() {
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);

        assertThrows(BadRequestException.class, () ->
                measurementScaleService.createScale(1L, requestWith(10L), "supabase-owner"));
    }

    @Test
    void createScale_preguntaDeOtroExperimento_lanzaBadRequest() {
        Experiment otroExperimento = new Experiment();
        otroExperimento.setId(2L);
        Phase otraFase = new Phase("Otra fase", 1, otroExperimento);
        otraFase.setId(200L);
        Question preguntaAjena = scaleQuestion(10L, otraFase);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(questionRepository.findById(10L)).thenReturn(Optional.of(preguntaAjena));

        assertThrows(BadRequestException.class, () ->
                measurementScaleService.createScale(1L, requestWith(10L, 11L), "supabase-owner"));
    }

    @Test
    void createScale_preguntaNoEsTipoScale_lanzaBadRequest() {
        Question preguntaTexto = new Question("Comenta libremente", QuestionType.TEXT, phase, 2);
        preguntaTexto.setId(12L);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(questionRepository.findById(10L)).thenReturn(Optional.of(scaleQuestion(10L, phase)));
        when(questionRepository.findById(12L)).thenReturn(Optional.of(preguntaTexto));

        assertThrows(BadRequestException.class, () ->
                measurementScaleService.createScale(1L, requestWith(10L, 12L), "supabase-owner"));
    }

    @Test
    void createScale_itemDuplicado_lanzaBadRequest() {
        // La pregunta 10 existe y es válida: así el BadRequestException que se lanza es
        // específicamente el de "ítem duplicado" (segunda vez que aparece 10), no el de
        // "pregunta no encontrada" que taparía la validación que se quiere probar aquí.
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(questionRepository.findById(10L)).thenReturn(Optional.of(scaleQuestion(10L, phase)));

        assertThrows(BadRequestException.class, () ->
                measurementScaleService.createScale(1L, requestWith(10L, 10L), "supabase-owner"));
    }

    @Test
    void createScale_datosCorrectos_creaEscala() {
        Question q1 = scaleQuestion(10L, phase);
        Question q2 = scaleQuestion(11L, phase);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);
        when(questionRepository.findById(10L)).thenReturn(Optional.of(q1));
        when(questionRepository.findById(11L)).thenReturn(Optional.of(q2));
        when(measurementScaleRepository.save(any(MeasurementScale.class)))
                .thenAnswer(invocation -> {
                    MeasurementScale scale = invocation.getArgument(0);
                    scale.setId(500L);
                    return scale;
                });

        MeasurementScaleDTO result = measurementScaleService.createScale(1L, requestWith(10L, 11L), "supabase-owner");

        assertEquals(500L, result.id());
        assertEquals("Escala de prueba", result.name());
        assertEquals(1L, result.experimentId());
        assertEquals(2, result.items().size());
    }

    @Test
    void deleteScale_noEncontrada_lanzaResourceNotFound() {
        when(measurementScaleRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                measurementScaleService.deleteScale(999L, "supabase-owner"));
    }

    @Test
    void deleteScale_sinPermiso_lanzaForbidden() {
        MeasurementScale scale = new MeasurementScale("Escala", experiment);
        scale.setId(500L);

        when(measurementScaleRepository.findById(500L)).thenReturn(Optional.of(scale));
        when(ownershipChecker.canModify(experiment, "otro-usuario")).thenReturn(false);

        assertThrows(ForbiddenException.class, () ->
                measurementScaleService.deleteScale(500L, "otro-usuario"));
    }

    @Test
    void deleteScale_experimentoNoEsDraft_lanzaBadRequest() {
        experiment.setStatus(ExperimentStatus.ACTIVE);
        MeasurementScale scale = new MeasurementScale("Escala", experiment);
        scale.setId(500L);

        when(measurementScaleRepository.findById(500L)).thenReturn(Optional.of(scale));
        when(ownershipChecker.canModify(experiment, "supabase-owner")).thenReturn(true);

        assertThrows(BadRequestException.class, () ->
                measurementScaleService.deleteScale(500L, "supabase-owner"));
    }
}
