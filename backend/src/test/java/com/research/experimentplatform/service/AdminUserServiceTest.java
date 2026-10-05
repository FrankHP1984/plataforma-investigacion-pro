package com.research.experimentplatform.service;

import com.research.experimentplatform.config.AppEnvironment;
import com.research.experimentplatform.dto.AdminUserDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.AdminAction;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Gestion de cuentas desde el panel. Lo importante: que cada accion deje rastro con su motivo y
// que el panel no permita dejarse fuera a uno mismo ni dejar la plataforma sin ADMIN.
@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private ExperimentRepository experimentRepository;
    @Mock
    private AdminAuditService auditService;
    @Mock
    private AppEnvironment appEnvironment;

    @InjectMocks
    private AdminUserService service;

    private User admin;
    private User ana;

    @BeforeEach
    void setUp() {
        admin = new User("supa-admin", "creador@epistelaris.test", UserRole.ADMIN);
        admin.setId(1L);
        ana = new User("supa-ana", "ana@example.test", UserRole.RESEARCHER);
        ana.setId(2L);
        lenient().when(userRepository.findBySupabaseId("supa-admin")).thenReturn(Optional.of(admin));
        lenient().when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        lenient().when(userRepository.findById(2L)).thenReturn(Optional.of(ana));
        lenient().when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(appEnvironment.isTestBenchEnabled()).thenReturn(true);
    }

    @Test
    void changeRole_aTester_cambiaElRolYLoRegistraConElMotivo() {
        AdminUserDTO dto = service.changeRole(2L, UserRole.TESTER, "Se une al banco de pruebas", "supa-admin");

        assertEquals(UserRole.TESTER, dto.role());
        verify(auditService).record(eq(admin), eq(AdminAction.ROLE_CHANGED), eq(AdminAuditService.TARGET_USER),
                eq(2L), eq("ana@example.test"), eq("RESEARCHER -> TESTER"), eq("Se une al banco de pruebas"));
    }

    @Test
    void changeRole_aTesterEnProduccion_seRechaza() {
        when(appEnvironment.isTestBenchEnabled()).thenReturn(false);

        assertThrows(BadRequestException.class,
                () -> service.changeRole(2L, UserRole.TESTER, "Banco de pruebas", "supa-admin"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void changeRole_sinMotivo_seRechaza() {
        assertThrows(BadRequestException.class, () -> service.changeRole(2L, UserRole.ADMIN, " ", "supa-admin"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void changeRole_aUnoMismo_seRechaza() {
        assertThrows(BadRequestException.class,
                () -> service.changeRole(1L, UserRole.RESEARCHER, "Me bajo el rol", "supa-admin"));
    }

    @Test
    void changeRole_alUltimoAdmin_seRechaza() {
        User otroAdmin = new User("supa-otro", "otro@epistelaris.test", UserRole.ADMIN);
        otroAdmin.setId(3L);
        when(userRepository.findById(3L)).thenReturn(Optional.of(otroAdmin));
        when(userRepository.countByRole(UserRole.ADMIN)).thenReturn(1L);

        assertThrows(BadRequestException.class,
                () -> service.changeRole(3L, UserRole.RESEARCHER, "Ya no colabora", "supa-admin"));
    }

    @Test
    void changeRole_deUnParticipante_seRechaza() {
        User participante = new User("supa-p", "p@example.test", UserRole.PARTICIPANT);
        participante.setId(4L);
        when(userRepository.findById(4L)).thenReturn(Optional.of(participante));

        assertThrows(BadRequestException.class,
                () -> service.changeRole(4L, UserRole.RESEARCHER, "Quiere investigar", "supa-admin"));
    }

    @Test
    void changeRole_aParticipante_seRechaza() {
        assertThrows(BadRequestException.class,
                () -> service.changeRole(2L, UserRole.PARTICIPANT, "x", "supa-admin"));
    }

    @Test
    void suspend_guardaQuienCuandoYPorQue() {
        AdminUserDTO dto = service.suspend(2L, "Suplantación de una universidad", "supa-admin");

        assertNotNull(dto.suspendedAt());
        assertEquals("Suplantación de una universidad", dto.suspendedReason());
        assertEquals(admin, ana.getSuspendedBy());
        verify(auditService).record(eq(admin), eq(AdminAction.USER_SUSPENDED), anyString(), eq(2L),
                anyString(), any(), eq("Suplantación de una universidad"));
    }

    @Test
    void suspend_aUnAdmin_exigeQuitarleAntesElRol() {
        User otroAdmin = new User("supa-otro", "otro@epistelaris.test", UserRole.ADMIN);
        otroAdmin.setId(3L);
        when(userRepository.findById(3L)).thenReturn(Optional.of(otroAdmin));

        assertThrows(BadRequestException.class, () -> service.suspend(3L, "x", "supa-admin"));
    }

    @Test
    void suspend_aUnoMismo_seRechaza() {
        assertThrows(BadRequestException.class, () -> service.suspend(1L, "x", "supa-admin"));
    }

    @Test
    void reactivate_quitaLaSuspension() {
        ana.setSuspendedAt(LocalDateTime.now());
        ana.setSuspendedReason("Error");

        AdminUserDTO dto = service.reactivate(2L, "Era un malentendido", "supa-admin");

        assertNull(dto.suspendedAt());
        assertNull(ana.getSuspendedBy());
        verify(auditService).record(eq(admin), eq(AdminAction.USER_REACTIVATED), anyString(), eq(2L),
                anyString(), any(), eq("Era un malentendido"));
    }

    @Test
    void reactivate_cuentaNoSuspendida_seRechaza() {
        assertThrows(BadRequestException.class, () -> service.reactivate(2L, "x", "supa-admin"));
    }
}
