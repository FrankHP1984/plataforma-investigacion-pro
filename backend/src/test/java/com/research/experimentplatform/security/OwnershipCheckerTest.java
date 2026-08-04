package com.research.experimentplatform.security;

import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.CollaboratorRole;
import com.research.experimentplatform.model.CollaboratorStatus;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentCollaborator;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentCollaboratorRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

// Matriz de permisos de la Fase B: cada rol del equipo (PI / colaborador / visor) contra cada
// nivel de acceso (ver / editar / acciones reservadas al PI), mas los estados que NO conceden
// permiso y la salvaguarda del owner historico.
@ExtendWith(MockitoExtension.class)
class OwnershipCheckerTest {

    @Mock
    private ExperimentRepository experimentRepository;

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private ExperimentCollaboratorRepository collaboratorRepository;

    @InjectMocks
    private OwnershipChecker ownershipChecker;

    private User dueno;
    private Experiment experimento;

    @BeforeEach
    void setUp() {
        dueno = new User("supa-dueno", "dueno@test.com", UserRole.RESEARCHER);
        dueno.setId(1L);
        experimento = new Experiment("Test", null, DesignType.LONGITUDINAL,
                ExperimentStatus.DRAFT, dueno);
        experimento.setId(10L);
    }

    // Registra en el mock un colaborador con el rol y estado indicados para ese supabaseId.
    private void dadoColaborador(String supabaseId, CollaboratorRole role, CollaboratorStatus status) {
        User u = new User(supabaseId, supabaseId + "@test.com", UserRole.RESEARCHER);
        ExperimentCollaborator c = new ExperimentCollaborator(experimento, u, role, status);
        when(collaboratorRepository.findByExperimentIdAndUserSupabaseId(10L, supabaseId))
                .thenReturn(Optional.of(c));
    }

    private void dadoSinVinculo(String supabaseId) {
        when(collaboratorRepository.findByExperimentIdAndUserSupabaseId(10L, supabaseId))
                .thenReturn(Optional.empty());
    }

    // --- Salvaguarda del owner historico ---

    @Nested
    class OwnerHistorico {

        @Test
        void owner_conservaTodosLosPermisos_aunqueNoTengaFilaDeColaborador() {
            // Sin stub de collaboratorRepository: el owner ni siquiera llega a consultarlo.
            assertTrue(ownershipChecker.canModify(experimento, "supa-dueno"));
            assertTrue(ownershipChecker.canView(experimento, "supa-dueno"));
            assertTrue(ownershipChecker.isPrincipalInvestigator(experimento, "supa-dueno"));
            assertDoesNotThrow(() -> ownershipChecker.checkPrincipalInvestigator(experimento, "supa-dueno"));
        }
    }

    // --- Investigador principal ---

    @Nested
    class InvestigadorPrincipal {

        @Test
        void pi_puedeVerEditarYEjecutarAccionesIrreversibles() {
            dadoColaborador("supa-pi", CollaboratorRole.PRINCIPAL_INVESTIGATOR, CollaboratorStatus.ACTIVE);

            assertTrue(ownershipChecker.canView(experimento, "supa-pi"));
            assertTrue(ownershipChecker.canModify(experimento, "supa-pi"));
            assertTrue(ownershipChecker.isPrincipalInvestigator(experimento, "supa-pi"));
            assertDoesNotThrow(() -> ownershipChecker.checkPrincipalInvestigator(experimento, "supa-pi"));
        }
    }

    // --- Colaborador ---

    @Nested
    class Colaborador {

        @Test
        void colaborador_puedeVerYEditar() {
            dadoColaborador("supa-colab", CollaboratorRole.COLLABORATOR, CollaboratorStatus.ACTIVE);

            assertTrue(ownershipChecker.canView(experimento, "supa-colab"));
            assertTrue(ownershipChecker.canModify(experimento, "supa-colab"));
        }

        @Test
        void colaborador_noPuedeEjecutarAccionesReservadasAlPi() {
            dadoColaborador("supa-colab", CollaboratorRole.COLLABORATOR, CollaboratorStatus.ACTIVE);

            assertFalse(ownershipChecker.isPrincipalInvestigator(experimento, "supa-colab"));
            assertThrows(ForbiddenException.class,
                    () -> ownershipChecker.checkPrincipalInvestigator(experimento, "supa-colab"));
        }
    }

    // --- Visor ---

    @Nested
    class Visor {

        @Test
        void visor_puedeVerPeroNoEditar() {
            dadoColaborador("supa-visor", CollaboratorRole.VIEWER, CollaboratorStatus.ACTIVE);

            assertTrue(ownershipChecker.canView(experimento, "supa-visor"));
            assertFalse(ownershipChecker.canModify(experimento, "supa-visor"));
        }

        @Test
        void visor_noPuedeEjecutarAccionesReservadasAlPi() {
            dadoColaborador("supa-visor", CollaboratorRole.VIEWER, CollaboratorStatus.ACTIVE);

            assertFalse(ownershipChecker.isPrincipalInvestigator(experimento, "supa-visor"));
            assertThrows(ForbiddenException.class,
                    () -> ownershipChecker.checkPrincipalInvestigator(experimento, "supa-visor"));
        }
    }

    // --- Estados que no conceden permiso ---

    @Nested
    class EstadosSinPermiso {

        @Test
        void invitacionPendiente_noConcedeNingunAcceso() {
            dadoColaborador("supa-pendiente", CollaboratorRole.COLLABORATOR, CollaboratorStatus.PENDING_INVITE);

            assertFalse(ownershipChecker.canView(experimento, "supa-pendiente"));
            assertFalse(ownershipChecker.canModify(experimento, "supa-pendiente"));
        }

        @Test
        void colaboradorExpulsado_pierdeElAcceso() {
            dadoColaborador("supa-expulsado", CollaboratorRole.COLLABORATOR, CollaboratorStatus.REMOVED);

            assertFalse(ownershipChecker.canView(experimento, "supa-expulsado"));
            assertFalse(ownershipChecker.canModify(experimento, "supa-expulsado"));
        }

        @Test
        void colaboradorQueAbandono_pierdeElAcceso() {
            dadoColaborador("supa-saliente", CollaboratorRole.COLLABORATOR, CollaboratorStatus.LEFT);

            assertFalse(ownershipChecker.canView(experimento, "supa-saliente"));
            assertFalse(ownershipChecker.canModify(experimento, "supa-saliente"));
        }

        @Test
        void invitacionRechazada_noConcedeAcceso() {
            dadoColaborador("supa-rechazo", CollaboratorRole.PRINCIPAL_INVESTIGATOR, CollaboratorStatus.DECLINED);

            assertFalse(ownershipChecker.canView(experimento, "supa-rechazo"));
            assertFalse(ownershipChecker.isPrincipalInvestigator(experimento, "supa-rechazo"));
        }

        @Test
        void usuarioSinVinculoAlguno_noTieneAcceso() {
            dadoSinVinculo("supa-ajeno");

            assertFalse(ownershipChecker.canView(experimento, "supa-ajeno"));
            assertFalse(ownershipChecker.canModify(experimento, "supa-ajeno"));
            assertFalse(ownershipChecker.isPrincipalInvestigator(experimento, "supa-ajeno"));
        }
    }

    // --- roleOf ---

    @Test
    void roleOf_devuelveElRolDelColaboradorActivo() {
        dadoColaborador("supa-visor", CollaboratorRole.VIEWER, CollaboratorStatus.ACTIVE);

        assertEquals(Optional.of(CollaboratorRole.VIEWER),
                ownershipChecker.roleOf(experimento, "supa-visor"));
    }

    @Test
    void roleOf_colaboradorNoActivo_devuelveVacio() {
        dadoColaborador("supa-pendiente", CollaboratorRole.COLLABORATOR, CollaboratorStatus.PENDING_INVITE);

        assertEquals(Optional.empty(), ownershipChecker.roleOf(experimento, "supa-pendiente"));
    }

    // --- checkExperimentOwnership ---

    @Test
    void checkExperimentOwnership_esElDueno_noLanza() {
        when(experimentRepository.findById(10L)).thenReturn(Optional.of(experimento));

        assertDoesNotThrow(() -> ownershipChecker.checkExperimentOwnership(10L, "supa-dueno"));
    }

    @Test
    void checkExperimentOwnership_colaboradorActivo_noLanza() {
        when(experimentRepository.findById(10L)).thenReturn(Optional.of(experimento));
        dadoColaborador("supa-colab", CollaboratorRole.COLLABORATOR, CollaboratorStatus.ACTIVE);

        assertDoesNotThrow(() -> ownershipChecker.checkExperimentOwnership(10L, "supa-colab"));
    }

    @Test
    void checkExperimentOwnership_visor_lanzaForbiddenPorqueNoEsEscritura() {
        when(experimentRepository.findById(10L)).thenReturn(Optional.of(experimento));
        dadoColaborador("supa-visor", CollaboratorRole.VIEWER, CollaboratorStatus.ACTIVE);

        assertThrows(ForbiddenException.class,
                () -> ownershipChecker.checkExperimentOwnership(10L, "supa-visor"));
    }

    @Test
    void checkExperimentOwnership_noEsElDueno_lanzaForbidden() {
        when(experimentRepository.findById(10L)).thenReturn(Optional.of(experimento));
        dadoSinVinculo("supa-otro");

        assertThrows(ForbiddenException.class,
                () -> ownershipChecker.checkExperimentOwnership(10L, "supa-otro"));
    }

    @Test
    void checkExperimentOwnership_experimentoNoExiste_lanzaResourceNotFound() {
        when(experimentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> ownershipChecker.checkExperimentOwnership(99L, "supa-dueno"));
    }

    // --- checkParticipantOwnership ---

    @Test
    void checkParticipantOwnership_tieneEnrollmentEnExperimentoDelInvestigador_noLanza() {
        when(enrollmentRepository.existsByParticipantIdAndExperimentOwnerSupabaseId(7L, "supa-dueno"))
                .thenReturn(true);

        assertDoesNotThrow(() -> ownershipChecker.checkParticipantOwnership(7L, "supa-dueno"));
    }

    @Test
    void checkParticipantOwnership_esColaboradorActivoDeEseExperimento_noLanza() {
        when(enrollmentRepository.existsByParticipantIdAndExperimentOwnerSupabaseId(7L, "supa-colab"))
                .thenReturn(false);
        when(collaboratorRepository.existsActiveCollaboratorForParticipant(7L, "supa-colab"))
                .thenReturn(true);

        assertDoesNotThrow(() -> ownershipChecker.checkParticipantOwnership(7L, "supa-colab"));
    }

    @Test
    void checkParticipantOwnership_sinRelacionConElInvestigador_lanzaForbidden() {
        when(enrollmentRepository.existsByParticipantIdAndExperimentOwnerSupabaseId(7L, "supa-otro"))
                .thenReturn(false);
        when(collaboratorRepository.existsActiveCollaboratorForParticipant(7L, "supa-otro"))
                .thenReturn(false);

        assertThrows(ForbiddenException.class,
                () -> ownershipChecker.checkParticipantOwnership(7L, "supa-otro"));
    }
}
