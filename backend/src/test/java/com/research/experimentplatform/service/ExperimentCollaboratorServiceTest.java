package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CollaboratorDTO;
import com.research.experimentplatform.dto.InviteCollaboratorRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.model.CollaboratorRole;
import com.research.experimentplatform.model.CollaboratorStatus;
import com.research.experimentplatform.model.CreditRole;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.ExperimentAuditAction;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentCollaborator;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.ExperimentCollaboratorRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Fase C: CRUD del equipo de investigacion. El foco esta en los dos invariantes del plan --
// un experimento nunca se queda sin PI, y solo el PI gestiona el equipo.
@ExtendWith(MockitoExtension.class)
class ExperimentCollaboratorServiceTest {

    @Mock
    private ExperimentCollaboratorRepository collaboratorRepository;
    @Mock
    private ExperimentRepository experimentRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private OwnershipChecker ownershipChecker;
    // Fase E: registrar en el historial y avisar por correo son efectos laterales del flujo, no
    // parte de su contrato, así que aquí se mockean y se verifican por separado.
    @Mock
    private AuditService auditService;
    @Mock
    private CollaborationMailService mailService;

    @InjectMocks
    private ExperimentCollaboratorService service;

    private User pi;
    private User colaborador;
    private Experiment experimento;

    @BeforeEach
    void setUp() {
        pi = new User("supa-pi", "pi@example.test", UserRole.RESEARCHER);
        pi.setId(1L);
        colaborador = new User("supa-colab", "colab@example.test", UserRole.RESEARCHER);
        colaborador.setId(2L);

        experimento = new Experiment("Estudio", null, DesignType.LONGITUDINAL,
                ExperimentStatus.DRAFT, pi);
        experimento.setId(10L);
    }

    private ExperimentCollaborator fila(Long id, User user, CollaboratorRole role, CollaboratorStatus status) {
        ExperimentCollaborator c = new ExperimentCollaborator(experimento, user, role, status);
        c.setId(id);
        return c;
    }

    private void dadoExperimentoExiste() {
        when(experimentRepository.findById(10L)).thenReturn(Optional.of(experimento));
    }

    // --- Invitar ---

    @Test
    void invite_datosCorrectos_creaInvitacionPendiente() {
        dadoExperimentoExiste();
        when(userRepository.findBySupabaseId("supa-pi")).thenReturn(Optional.of(pi));
        when(collaboratorRepository.findVigenteByExperimentAndEmail(10L, "nuevo@example.test"))
                .thenReturn(List.of());
        when(userRepository.findByEmail("nuevo@example.test")).thenReturn(Optional.empty());
        when(collaboratorRepository.save(any(ExperimentCollaborator.class))).thenAnswer(i -> i.getArgument(0));

        CollaboratorDTO dto = service.invite(10L,
                new InviteCollaboratorRequest("nuevo@example.test", CollaboratorRole.COLLABORATOR), "supa-pi");

        assertEquals(CollaboratorStatus.PENDING_INVITE, dto.status());
        assertEquals(CollaboratorRole.COLLABORATOR, dto.role());
        assertEquals("nuevo@example.test", dto.email());
    }

    @Test
    void invite_quienNoEsPi_lanzaForbidden() {
        dadoExperimentoExiste();
        doThrow(new ForbiddenException("solo el PI"))
                .when(ownershipChecker).checkPrincipalInvestigator(experimento, "supa-colab");

        assertThrows(ForbiddenException.class, () -> service.invite(10L,
                new InviteCollaboratorRequest("otro@example.test", CollaboratorRole.COLLABORATOR), "supa-colab"));
        verify(collaboratorRepository, never()).save(any());
    }

    @Test
    void invite_conRolDePi_lanzaBadRequestPorqueSeTransfiere() {
        dadoExperimentoExiste();

        assertThrows(BadRequestException.class, () -> service.invite(10L,
                new InviteCollaboratorRequest("otro@example.test", CollaboratorRole.PRINCIPAL_INVESTIGATOR),
                "supa-pi"));
    }

    @Test
    void invite_aTiMismo_lanzaBadRequest() {
        dadoExperimentoExiste();
        when(userRepository.findBySupabaseId("supa-pi")).thenReturn(Optional.of(pi));

        assertThrows(BadRequestException.class, () -> service.invite(10L,
                new InviteCollaboratorRequest("pi@example.test", CollaboratorRole.COLLABORATOR), "supa-pi"));
    }

    @Test
    void invite_aAlguienYaInvitado_lanzaBadRequest() {
        dadoExperimentoExiste();
        when(userRepository.findBySupabaseId("supa-pi")).thenReturn(Optional.of(pi));
        when(collaboratorRepository.findVigenteByExperimentAndEmail(10L, "colab@example.test"))
                .thenReturn(List.of(fila(2L, colaborador, CollaboratorRole.COLLABORATOR, CollaboratorStatus.ACTIVE)));

        assertThrows(BadRequestException.class, () -> service.invite(10L,
                new InviteCollaboratorRequest("colab@example.test", CollaboratorRole.VIEWER), "supa-pi"));
    }

    // --- Aceptar / rechazar ---

    @Test
    void accept_invitacionDirigidaAMi_pasaAActiva() {
        ExperimentCollaborator inv = fila(5L, colaborador, CollaboratorRole.COLLABORATOR,
                CollaboratorStatus.PENDING_INVITE);
        when(collaboratorRepository.findById(5L)).thenReturn(Optional.of(inv));
        when(userRepository.findBySupabaseId("supa-colab")).thenReturn(Optional.of(colaborador));
        when(collaboratorRepository.save(any(ExperimentCollaborator.class))).thenAnswer(i -> i.getArgument(0));

        CollaboratorDTO dto = service.accept(5L, "supa-colab");

        assertEquals(CollaboratorStatus.ACTIVE, dto.status());
    }

    @Test
    void decline_invitacionDirigidaAMi_quedaRechazada() {
        ExperimentCollaborator inv = fila(5L, colaborador, CollaboratorRole.VIEWER,
                CollaboratorStatus.PENDING_INVITE);
        when(collaboratorRepository.findById(5L)).thenReturn(Optional.of(inv));
        when(userRepository.findBySupabaseId("supa-colab")).thenReturn(Optional.of(colaborador));
        when(collaboratorRepository.save(any(ExperimentCollaborator.class))).thenAnswer(i -> i.getArgument(0));

        assertEquals(CollaboratorStatus.DECLINED, service.decline(5L, "supa-colab").status());
    }

    @Test
    void accept_invitacionDeOtraPersona_lanzaForbidden() {
        ExperimentCollaborator inv = fila(5L, colaborador, CollaboratorRole.COLLABORATOR,
                CollaboratorStatus.PENDING_INVITE);
        when(collaboratorRepository.findById(5L)).thenReturn(Optional.of(inv));
        User intruso = new User("supa-intruso", "intruso@example.test", UserRole.RESEARCHER);
        when(userRepository.findBySupabaseId("supa-intruso")).thenReturn(Optional.of(intruso));

        assertThrows(ForbiddenException.class, () -> service.accept(5L, "supa-intruso"));
    }

    @Test
    void accept_invitacionYaRespondida_lanzaBadRequest() {
        ExperimentCollaborator inv = fila(5L, colaborador, CollaboratorRole.COLLABORATOR,
                CollaboratorStatus.ACTIVE);
        when(collaboratorRepository.findById(5L)).thenReturn(Optional.of(inv));

        assertThrows(BadRequestException.class, () -> service.accept(5L, "supa-colab"));
    }

    // --- Cambiar rol ---

    @Test
    void changeRole_colaboradorAVisor_funciona() {
        dadoExperimentoExiste();
        ExperimentCollaborator c = fila(5L, colaborador, CollaboratorRole.COLLABORATOR, CollaboratorStatus.ACTIVE);
        when(collaboratorRepository.findById(5L)).thenReturn(Optional.of(c));
        when(collaboratorRepository.save(any(ExperimentCollaborator.class))).thenAnswer(i -> i.getArgument(0));

        assertEquals(CollaboratorRole.VIEWER,
                service.changeRole(10L, 5L, CollaboratorRole.VIEWER, "supa-pi").role());
    }

    @Test
    void changeRole_sobreElPi_lanzaBadRequest() {
        dadoExperimentoExiste();
        ExperimentCollaborator elPi = fila(1L, pi, CollaboratorRole.PRINCIPAL_INVESTIGATOR, CollaboratorStatus.ACTIVE);
        when(collaboratorRepository.findById(1L)).thenReturn(Optional.of(elPi));

        assertThrows(BadRequestException.class,
                () -> service.changeRole(10L, 1L, CollaboratorRole.VIEWER, "supa-pi"));
    }

    @Test
    void changeRole_aRolDePi_lanzaBadRequestPorqueSeTransfiere() {
        dadoExperimentoExiste();
        ExperimentCollaborator c = fila(5L, colaborador, CollaboratorRole.COLLABORATOR, CollaboratorStatus.ACTIVE);
        when(collaboratorRepository.findById(5L)).thenReturn(Optional.of(c));

        assertThrows(BadRequestException.class,
                () -> service.changeRole(10L, 5L, CollaboratorRole.PRINCIPAL_INVESTIGATOR, "supa-pi"));
    }

    // --- Expulsar ---

    @Test
    void remove_colaborador_conservaLaFilaComoRemoved() {
        dadoExperimentoExiste();
        ExperimentCollaborator c = fila(5L, colaborador, CollaboratorRole.COLLABORATOR, CollaboratorStatus.ACTIVE);
        when(collaboratorRepository.findById(5L)).thenReturn(Optional.of(c));

        service.remove(10L, 5L, "supa-pi");

        assertEquals(CollaboratorStatus.REMOVED, c.getStatus());
        // Se conserva el rastro: nunca se borra la fila.
        verify(collaboratorRepository, never()).delete(any());
        verify(collaboratorRepository).save(c);
    }

    @Test
    void remove_alPi_lanzaBadRequest() {
        dadoExperimentoExiste();
        ExperimentCollaborator elPi = fila(1L, pi, CollaboratorRole.PRINCIPAL_INVESTIGATOR, CollaboratorStatus.ACTIVE);
        when(collaboratorRepository.findById(1L)).thenReturn(Optional.of(elPi));

        assertThrows(BadRequestException.class, () -> service.remove(10L, 1L, "supa-pi"));
    }

    // --- Abandonar ---

    @Test
    void leave_colaborador_quedaComoLeft() {
        dadoExperimentoExiste();
        ExperimentCollaborator c = fila(5L, colaborador, CollaboratorRole.COLLABORATOR, CollaboratorStatus.ACTIVE);
        when(collaboratorRepository.findByExperimentIdAndUserSupabaseId(10L, "supa-colab"))
                .thenReturn(Optional.of(c));
        when(ownershipChecker.isPrincipalInvestigator(experimento, "supa-colab")).thenReturn(false);

        service.leave(10L, "supa-colab");

        assertEquals(CollaboratorStatus.LEFT, c.getStatus());
    }

    @Test
    void leave_siendoPi_lanzaBadRequestPorqueDejariaElExperimentoSinPi() {
        dadoExperimentoExiste();
        ExperimentCollaborator elPi = fila(1L, pi, CollaboratorRole.PRINCIPAL_INVESTIGATOR, CollaboratorStatus.ACTIVE);
        when(collaboratorRepository.findByExperimentIdAndUserSupabaseId(10L, "supa-pi"))
                .thenReturn(Optional.of(elPi));

        assertThrows(BadRequestException.class, () -> service.leave(10L, "supa-pi"));
        assertEquals(CollaboratorStatus.ACTIVE, elPi.getStatus());
    }

    @Test
    void leave_sinPertenecerAlEquipo_lanzaForbidden() {
        dadoExperimentoExiste();
        when(collaboratorRepository.findByExperimentIdAndUserSupabaseId(10L, "supa-ajeno"))
                .thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class, () -> service.leave(10L, "supa-ajeno"));
    }

    // --- Transferir el rol de PI ---

    @Test
    void transferPi_intercambiaLosRolesYSincronizaElOwner() {
        dadoExperimentoExiste();
        ExperimentCollaborator destino = fila(5L, colaborador, CollaboratorRole.COLLABORATOR,
                CollaboratorStatus.ACTIVE);
        ExperimentCollaborator saliente = fila(1L, pi, CollaboratorRole.PRINCIPAL_INVESTIGATOR,
                CollaboratorStatus.ACTIVE);
        when(collaboratorRepository.findById(5L)).thenReturn(Optional.of(destino));
        when(collaboratorRepository.findByExperimentIdAndStatus(10L, CollaboratorStatus.ACTIVE))
                .thenReturn(List.of(saliente, destino));
        when(collaboratorRepository.save(any(ExperimentCollaborator.class))).thenAnswer(i -> i.getArgument(0));

        CollaboratorDTO nuevoPi = service.transferPrincipalInvestigator(10L, 5L, "supa-pi");

        assertEquals(CollaboratorRole.PRINCIPAL_INVESTIGATOR, nuevoPi.role());
        assertEquals(CollaboratorRole.COLLABORATOR, saliente.getRole());
        // Critico: si el owner no se sincroniza, el PI saliente conservaria permisos por la
        // salvaguarda del owner historico en OwnershipChecker.
        assertEquals(colaborador, experimento.getOwner());
        verify(experimentRepository).save(experimento);
    }

    @Test
    void transferPi_aAlguienQueNoHaAceptado_lanzaBadRequest() {
        dadoExperimentoExiste();
        ExperimentCollaborator destino = fila(5L, colaborador, CollaboratorRole.COLLABORATOR,
                CollaboratorStatus.PENDING_INVITE);
        when(collaboratorRepository.findById(5L)).thenReturn(Optional.of(destino));

        assertThrows(BadRequestException.class,
                () -> service.transferPrincipalInvestigator(10L, 5L, "supa-pi"));
    }

    @Test
    void transferPi_quienNoEsPi_lanzaForbidden() {
        dadoExperimentoExiste();
        doThrow(new ForbiddenException("solo el PI"))
                .when(ownershipChecker).checkPrincipalInvestigator(experimento, "supa-colab");

        assertThrows(ForbiddenException.class,
                () -> service.transferPrincipalInvestigator(10L, 5L, "supa-colab"));
    }

    // --- Lectura ---

    @Test
    void listTeam_sinPermisoDeLectura_lanzaForbidden() {
        dadoExperimentoExiste();
        when(ownershipChecker.canView(experimento, "supa-ajeno")).thenReturn(false);

        assertThrows(ForbiddenException.class, () -> service.listTeam(10L, "supa-ajeno"));
    }

    @Test
    void listTeam_omiteLosVinculosYaTerminados() {
        dadoExperimentoExiste();
        when(ownershipChecker.canView(experimento, "supa-pi")).thenReturn(true);
        when(collaboratorRepository.findByExperimentId(10L)).thenReturn(List.of(
                fila(1L, pi, CollaboratorRole.PRINCIPAL_INVESTIGATOR, CollaboratorStatus.ACTIVE),
                fila(5L, colaborador, CollaboratorRole.COLLABORATOR, CollaboratorStatus.REMOVED)));

        List<CollaboratorDTO> equipo = service.listTeam(10L, "supa-pi");

        assertEquals(1, equipo.size());
        assertEquals(CollaboratorRole.PRINCIPAL_INVESTIGATOR, equipo.get(0).role());
    }

    // --- Fase E: correo, historial y roles CRediT ---

    @Test
    void invite_avisaPorCorreoYRegistraEnElHistorial() {
        dadoExperimentoExiste();
        when(userRepository.findBySupabaseId("supa-pi")).thenReturn(Optional.of(pi));
        when(collaboratorRepository.findVigenteByExperimentAndEmail(10L, "nuevo@example.test"))
                .thenReturn(List.of());
        when(userRepository.findByEmail("nuevo@example.test")).thenReturn(Optional.empty());
        when(collaboratorRepository.save(any(ExperimentCollaborator.class))).thenAnswer(i -> i.getArgument(0));

        service.invite(10L, new InviteCollaboratorRequest("nuevo@example.test",
                CollaboratorRole.VIEWER), "supa-pi");

        verify(mailService).sendCollaboratorInvitation(
                eq("nuevo@example.test"), any(), eq("Estudio"), eq(CollaboratorRole.VIEWER));
        verify(auditService).record(eq(experimento), eq(pi),
                eq(ExperimentAuditAction.COLLABORATOR_INVITED), eq("nuevo@example.test"), any());
    }

    @Test
    void updateCreditRoles_cadaInvestigadorPuedeDeclararLosSuyos() {
        dadoExperimentoExiste();
        ExperimentCollaborator c = fila(5L, colaborador, CollaboratorRole.COLLABORATOR, CollaboratorStatus.ACTIVE);
        when(collaboratorRepository.findById(5L)).thenReturn(Optional.of(c));
        when(collaboratorRepository.save(any(ExperimentCollaborator.class))).thenAnswer(i -> i.getArgument(0));

        CollaboratorDTO dto = service.updateCreditRoles(10L, 5L,
                Set.of(CreditRole.FORMAL_ANALYSIS, CreditRole.METHODOLOGY), "supa-colab");

        assertEquals(Set.of(CreditRole.FORMAL_ANALYSIS, CreditRole.METHODOLOGY), dto.creditRoles());
        // Declarar contribucion no toca los permisos: el rol sigue siendo el mismo.
        assertEquals(CollaboratorRole.COLLABORATOR, dto.role());
        // Y no se exige ser PI para declarar la propia contribucion.
        verify(ownershipChecker, never()).checkPrincipalInvestigator(any(), any());
    }

    @Test
    void updateCreditRoles_sobreOtraPersona_exigeSerPi() {
        dadoExperimentoExiste();
        ExperimentCollaborator c = fila(5L, colaborador, CollaboratorRole.COLLABORATOR, CollaboratorStatus.ACTIVE);
        when(collaboratorRepository.findById(5L)).thenReturn(Optional.of(c));
        doThrow(new ForbiddenException("solo el PI"))
                .when(ownershipChecker).checkPrincipalInvestigator(experimento, "supa-otro");

        assertThrows(ForbiddenException.class, () -> service.updateCreditRoles(
                10L, 5L, Set.of(CreditRole.SUPERVISION), "supa-otro"));
    }

    @Test
    void updateCreditRoles_conjuntoVacio_borraLaContribucionDeclarada() {
        dadoExperimentoExiste();
        ExperimentCollaborator c = fila(5L, colaborador, CollaboratorRole.COLLABORATOR, CollaboratorStatus.ACTIVE);
        c.getCreditRoles().add(CreditRole.SOFTWARE);
        when(collaboratorRepository.findById(5L)).thenReturn(Optional.of(c));
        when(collaboratorRepository.save(any(ExperimentCollaborator.class))).thenAnswer(i -> i.getArgument(0));

        // No declarar contribucion es una respuesta valida, no un error.
        CollaboratorDTO dto = service.updateCreditRoles(10L, 5L, Set.of(), "supa-colab");

        assertTrue(dto.creditRoles().isEmpty());
    }

    @Test
    void myPendingInvitations_incluyeLasLigadasAlUsuarioYLasEnviadasASuEmail() {
        when(userRepository.findBySupabaseId("supa-colab")).thenReturn(Optional.of(colaborador));
        when(collaboratorRepository.findByUserSupabaseIdAndStatus("supa-colab", CollaboratorStatus.PENDING_INVITE))
                .thenReturn(List.of(fila(5L, colaborador, CollaboratorRole.COLLABORATOR,
                        CollaboratorStatus.PENDING_INVITE)));
        ExperimentCollaborator porEmail = fila(6L, null, CollaboratorRole.VIEWER,
                CollaboratorStatus.PENDING_INVITE);
        porEmail.setInvitedEmail("colab@example.test");
        when(collaboratorRepository.findByInvitedEmailIgnoreCaseAndUserIsNullAndStatus(
                "colab@example.test", CollaboratorStatus.PENDING_INVITE)).thenReturn(List.of(porEmail));

        assertEquals(2, service.myPendingInvitations("supa-colab").size());
    }
}
