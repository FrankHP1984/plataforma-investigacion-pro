package com.research.experimentplatform.service;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.ParticipantRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// /users/sync lo llama el cliente con el rol que el mismo elige. ADMIN y TESTER son roles
// concedidos: sincronizar nunca puede asignarlos ni quitarlos.
@ExtendWith(MockitoExtension.class)
class UserServiceSyncTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private ExperimentRepository experimentRepository;
    @Mock
    private ParticipantRepository participantRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private ResponseRepository responseRepository;

    @InjectMocks
    private UserService userService;

    private void guardarDevuelveLoMismo() {
        lenient().when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"ADMIN", "TESTER"})
    void sync_pedirUnRolConcedido_seRechazaSinTocarLaBase(UserRole rol) {
        assertThrows(BadRequestException.class,
                () -> userService.syncUser("supa-1", "intruso@example.test", rol, null, null));
        verify(userRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"ADMIN", "TESTER"})
    void sync_cuentaConRolConcedido_noSeDegradaAlSincronizar(UserRole rol) {
        guardarDevuelveLoMismo();
        User cuenta = new User("supa-1", "equipo@epistelaris.test", rol);
        when(userRepository.findBySupabaseId("supa-1")).thenReturn(Optional.of(cuenta));

        userService.syncUser("supa-1", "equipo@epistelaris.test", UserRole.PARTICIPANT, null, null);

        assertEquals(rol, cuenta.getRole());
    }

    @Test
    void sync_usuarioNuevo_recibeElRolPedidoSiEsDeLosElegibles() {
        guardarDevuelveLoMismo();
        when(userRepository.findBySupabaseId("supa-2")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("ana@example.test")).thenReturn(Optional.empty());

        UserService.SyncResult resultado =
                userService.syncUser("supa-2", "ana@example.test", UserRole.RESEARCHER, "Ana", "Ruiz");

        assertEquals(UserRole.RESEARCHER, resultado.user().role());
    }

    @Test
    void sync_entreInvestigadorYParticipante_sigueCambiandoComoAntes() {
        guardarDevuelveLoMismo();
        User cuenta = new User("supa-3", "pablo@example.test", UserRole.PARTICIPANT);
        when(userRepository.findBySupabaseId("supa-3")).thenReturn(Optional.of(cuenta));

        userService.syncUser("supa-3", "pablo@example.test", UserRole.RESEARCHER, null, null);

        assertEquals(UserRole.RESEARCHER, cuenta.getRole());
    }
}
