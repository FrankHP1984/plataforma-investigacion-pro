package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CreateExperimentRequest;
import com.research.experimentplatform.dto.ExperimentDTO;
import com.research.experimentplatform.dto.UpdateExperimentRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.model.Question;
import com.research.experimentplatform.model.QuestionType;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentCollaboratorRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.GroupRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.repository.UserRepository;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExperimentServiceTest {

    @Mock
    private ExperimentRepository experimentRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PhaseRepository phaseRepository;
    @Mock
    private GroupRepository groupRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private ResponseRepository responseRepository;
    @Mock
    private ExperimentCollaboratorRepository collaboratorRepository;
    @Mock
    private OwnershipChecker ownershipChecker;
    @Mock
    private AllocationService allocationService;
    @Mock
    private ConsentDocumentService consentDocumentService;

    // ExperimentValidator se construye real (no mockeado) para seguir verificando
    // el comportamiento end-to-end del Service, igual que antes del refactor.
    private ExperimentService experimentService;

    private User investigador;

    @BeforeEach
    void setUp() {
        investigador = new User("supa-inv-1", "investigador@test.com", UserRole.RESEARCHER);
        investigador.setId(1L);

        DesignTypeRulesRegistry registry = new DesignTypeRulesRegistry(List.of(
                new CrossSectionalRules(),
                new PretestPosttestRules(phaseRepository, questionRepository, responseRepository),
                new LongitudinalRules(),
                new WithinSubjectsRules(phaseRepository, questionRepository, responseRepository, enrollmentRepository),
                new BetweenSubjectsRules(groupRepository)
        ));
        ExperimentValidator experimentValidator = new ExperimentValidator(
                phaseRepository, groupRepository, new DateRangeValidator(), new StatusTransitionValidator(), registry);
        experimentService = new ExperimentService(
                experimentRepository, userRepository, enrollmentRepository, collaboratorRepository,
                ownershipChecker, experimentValidator, registry, allocationService, consentDocumentService);
    }

    private static Question preguntaDePrueba() {
        return new Question("¿Pregunta de prueba?", QuestionType.TEXT, null, 1);
    }

    // --- createExperiment ---

    @Test
    void createExperiment_datosCorrectos_devuelveExperimentoEnDraft() {
        CreateExperimentRequest request = new CreateExperimentRequest(
                "Mi experimento", "Descripción", DesignType.PRETEST_POSTTEST,
                null, null, null, null);

        when(userRepository.findBySupabaseId("supa-inv-1")).thenReturn(Optional.of(investigador));
        when(experimentRepository.save(any(Experiment.class))).thenAnswer(i -> {
            Experiment e = i.getArgument(0);
            e.setId(1L);
            return e;
        });

        ExperimentDTO result = experimentService.createExperiment(request, "supa-inv-1");

        assertNotNull(result);
        assertEquals("Mi experimento", result.getTitle());
        assertEquals(ExperimentStatus.DRAFT, result.getStatus());
    }

    @Test
    void createExperiment_conTextoDeConsentimiento_loGuardaEnElExperimento() {
        CreateExperimentRequest request = new CreateExperimentRequest(
                "Experimento con contrato", null, DesignType.BETWEEN_SUBJECTS,
                null, null, "Texto del contrato de participación.", null);

        when(userRepository.findBySupabaseId("supa-inv-1")).thenReturn(Optional.of(investigador));
        when(experimentRepository.save(any(Experiment.class))).thenAnswer(i -> {
            Experiment e = i.getArgument(0);
            e.setId(1L);
            return e;
        });

        ExperimentDTO result = experimentService.createExperiment(request, "supa-inv-1");

        assertEquals("Texto del contrato de participación.", result.getConsentText());
    }

    // --- updateExperiment ---

    @Test
    void updateExperiment_transicionDraftAActive_funciona() {
        Experiment experimento = new Experiment("Test", null, DesignType.LONGITUDINAL,
                ExperimentStatus.DRAFT, investigador);
        experimento.setId(1L);

        UpdateExperimentRequest request = new UpdateExperimentRequest(
                null, null, null, null, null, ExperimentStatus.ACTIVE, null, null);

        Phase fase1 = new Phase(); fase1.setId(1L); fase1.setPhaseOrder(1);
        fase1.setStartDate(LocalDateTime.now().minusDays(10));
        fase1.getQuestions().add(preguntaDePrueba());
        Phase fase2 = new Phase(); fase2.setId(2L); fase2.setPhaseOrder(2);
        fase2.setStartDate(LocalDateTime.now().minusDays(5));
        fase2.getQuestions().add(preguntaDePrueba());

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canModify(experimento, "supa-inv-1")).thenReturn(true);
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(fase1, fase2));
        when(enrollmentRepository.findByExperimentIdAndStatus(1L, com.research.experimentplatform.model.EnrollmentStatus.PENDING))
                .thenReturn(java.util.List.of());
        when(experimentRepository.save(any(Experiment.class))).thenAnswer(i -> i.getArgument(0));

        ExperimentDTO result = experimentService.updateExperiment(1L, request, "supa-inv-1");

        assertEquals(ExperimentStatus.ACTIVE, result.getStatus());
    }

    @Test
    void updateExperiment_alActivar_reparaSecuenciaWithinPendiente() {
        Experiment experimento = new Experiment("Within", null, DesignType.WITHIN_SUBJECTS,
                ExperimentStatus.DRAFT, investigador);
        experimento.setId(1L);
        Phase fase1 = new Phase();
        fase1.setId(10L);
        fase1.setPhaseOrder(1);
        fase1.getQuestions().add(preguntaDePrueba());
        Phase fase2 = new Phase();
        fase2.setId(11L);
        fase2.setPhaseOrder(2);
        fase2.getQuestions().add(preguntaDePrueba());
        com.research.experimentplatform.model.Participant participant =
                new com.research.experimentplatform.model.Participant(investigador);
        participant.setId(20L);
        com.research.experimentplatform.model.Enrollment pending =
                new com.research.experimentplatform.model.Enrollment(participant, experimento,
                        com.research.experimentplatform.model.EnrollmentStatus.PENDING);
        UpdateExperimentRequest request = new UpdateExperimentRequest(
                null, null, null, null, null, ExperimentStatus.ACTIVE, null, null);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canModify(experimento, "supa-inv-1")).thenReturn(true);
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(fase1, fase2));
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(fase1, fase2));
        when(enrollmentRepository.findByExperimentIdAndStatus(1L,
                com.research.experimentplatform.model.EnrollmentStatus.PENDING)).thenReturn(List.of(pending));
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(pending));
        when(enrollmentRepository.saveAll(any())).thenAnswer(i -> i.getArgument(0));
        when(experimentRepository.save(any(Experiment.class))).thenAnswer(i -> i.getArgument(0));

        experimentService.updateExperiment(1L, request, "supa-inv-1");

        assertEquals(com.research.experimentplatform.model.EnrollmentStatus.ACTIVE, pending.getStatus());
        assertEquals("11,10", pending.getPhaseSequence());
    }

    @Test
    void updateExperiment_transicionActivaADraft_lanzaBadRequest() {
        Experiment experimento = new Experiment("Test", null, DesignType.LONGITUDINAL,
                ExperimentStatus.ACTIVE, investigador);
        experimento.setId(1L);

        // No se puede volver de ACTIVE a DRAFT
        UpdateExperimentRequest request = new UpdateExperimentRequest(
                null, null, null, null, null, ExperimentStatus.DRAFT, null, null);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canModify(experimento, "supa-inv-1")).thenReturn(true);

        assertThrows(BadRequestException.class, () ->
                experimentService.updateExperiment(1L, request, "supa-inv-1"));
    }

    @Test
    void updateExperiment_transicionFinishedAActive_lanzaBadRequest() {
        Experiment experimento = new Experiment("Test", null, DesignType.LONGITUDINAL,
                ExperimentStatus.FINISHED, investigador);
        experimento.setId(1L);

        UpdateExperimentRequest request = new UpdateExperimentRequest(
                null, null, null, null, null, ExperimentStatus.ACTIVE, null, null);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canModify(experimento, "supa-inv-1")).thenReturn(true);

        assertThrows(BadRequestException.class, () ->
                experimentService.updateExperiment(1L, request, "supa-inv-1"));
    }

    @Test
    void updateExperiment_usuarioNoEsElDueno_lanzaForbidden() {
        Experiment experimento = new Experiment("Test", null, DesignType.LONGITUDINAL,
                ExperimentStatus.DRAFT, investigador);
        experimento.setId(1L);

        UpdateExperimentRequest request = new UpdateExperimentRequest(
                "Nuevo título", null, null, null, null, null, null, null);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canModify(experimento, "supa-otro")).thenReturn(false);

        // "supa-otro" intenta modificar un experimento que no le pertenece
        assertThrows(ForbiddenException.class, () ->
                experimentService.updateExperiment(1L, request, "supa-otro"));
    }

    // --- deleteExperiment ---

    @Test
    void deleteExperiment_usuarioNoEsElDueno_lanzaForbidden() {
        Experiment experimento = new Experiment("Test", null, DesignType.LONGITUDINAL,
                ExperimentStatus.DRAFT, investigador);
        experimento.setId(1L);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        // Borrar es irreversible: desde la Fase B lo controla checkPrincipalInvestigator,
        // no el permiso de escritura genérico.
        doThrow(new ForbiddenException("no eres el PI"))
                .when(ownershipChecker).checkPrincipalInvestigator(experimento, "supa-otro");

        assertThrows(ForbiddenException.class, () ->
                experimentService.deleteExperiment(1L, "supa-otro"));
    }

    @Test
    void deleteExperiment_colaboradorSinRolDePi_lanzaForbidden() {
        Experiment experimento = new Experiment("Test", null, DesignType.LONGITUDINAL,
                ExperimentStatus.DRAFT, investigador);
        experimento.setId(1L);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        doThrow(new ForbiddenException("solo el PI puede borrar"))
                .when(ownershipChecker).checkPrincipalInvestigator(experimento, "supa-colaborador");

        assertThrows(ForbiddenException.class, () ->
                experimentService.deleteExperiment(1L, "supa-colaborador"));
    }

    @Test
    void finishExperiment_colaboradorSinRolDePi_lanzaForbidden() {
        Experiment experimento = new Experiment("Test", null, DesignType.LONGITUDINAL,
                ExperimentStatus.ACTIVE, investigador);
        experimento.setId(1L);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        doThrow(new ForbiddenException("solo el PI puede finalizar"))
                .when(ownershipChecker).checkPrincipalInvestigator(experimento, "supa-colaborador");

        assertThrows(ForbiddenException.class, () ->
                experimentService.finishExperiment(1L, "supa-colaborador"));
    }

    @Test
    void updateExperiment_colaboradorIntentaActivar_lanzaForbidden() {
        Experiment experimento = new Experiment("Test", null, DesignType.LONGITUDINAL,
                ExperimentStatus.DRAFT, investigador);
        experimento.setId(1L);

        UpdateExperimentRequest request = new UpdateExperimentRequest(
                null, null, null, null, null, ExperimentStatus.ACTIVE, null, null);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        // El colaborador sí puede editar (canModify true), pero activar le está vedado.
        when(ownershipChecker.canModify(experimento, "supa-colaborador")).thenReturn(true);
        doThrow(new ForbiddenException("solo el PI puede activar"))
                .when(ownershipChecker).checkPrincipalInvestigator(experimento, "supa-colaborador");

        assertThrows(ForbiddenException.class, () ->
                experimentService.updateExperiment(1L, request, "supa-colaborador"));
    }

    @Test
    void updateExperiment_colaboradorEditaTitulo_noRequiereSerPi() {
        Experiment experimento = new Experiment("Test", null, DesignType.LONGITUDINAL,
                ExperimentStatus.DRAFT, investigador);
        experimento.setId(1L);

        UpdateExperimentRequest request = new UpdateExperimentRequest(
                "Nuevo título", null, null, null, null, null, null, null);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experimento));
        when(ownershipChecker.canModify(experimento, "supa-colaborador")).thenReturn(true);
        when(experimentRepository.save(any(Experiment.class))).thenAnswer(i -> i.getArgument(0));

        ExperimentDTO result = experimentService.updateExperiment(1L, request, "supa-colaborador");

        assertEquals("Nuevo título", result.getTitle());
        verify(ownershipChecker, never()).checkPrincipalInvestigator(any(), any());
    }
}
