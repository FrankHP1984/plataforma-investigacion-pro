package com.research.experimentplatform.service;

import com.research.experimentplatform.model.AdminAction;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

// ADMIN_EMAILS solo promociona, y solo con el correo confirmado por Supabase.
@ExtendWith(MockitoExtension.class)
class AdminBootstrapServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private AdminAuditService auditService;

    private AdminBootstrapService service(String emails) {
        return new AdminBootstrapService(emails, userRepository, auditService);
    }

    @Test
    void correoListadoYConfirmado_pasaAAdminYQuedaRegistrado() {
        User creador = new User("supa-1", "Creador@Epistelaris.test", UserRole.RESEARCHER);

        assertTrue(service(" otro@x.test , creador@epistelaris.test ").promoteIfListed(creador, true));

        assertEquals(UserRole.ADMIN, creador.getRole());
        verify(userRepository).save(creador);
        verify(auditService).record(eq(creador), eq(AdminAction.ADMIN_BOOTSTRAPPED), anyString(), any(),
                anyString(), anyString(), anyString());
    }

    @Test
    void correoListadoSinConfirmar_noSePromociona() {
        User creador = new User("supa-1", "creador@epistelaris.test", UserRole.RESEARCHER);

        assertFalse(service("creador@epistelaris.test").promoteIfListed(creador, false));

        assertEquals(UserRole.RESEARCHER, creador.getRole());
        verify(userRepository, never()).save(any());
    }

    @Test
    void correoNoListado_noSePromociona() {
        User ana = new User("supa-2", "ana@example.test", UserRole.RESEARCHER);

        assertFalse(service("creador@epistelaris.test").promoteIfListed(ana, true));
        assertEquals(UserRole.RESEARCHER, ana.getRole());
    }

    @Test
    void sinVariableConfigurada_nadieSePromociona() {
        User creador = new User("supa-1", "creador@epistelaris.test", UserRole.RESEARCHER);

        assertFalse(service("").promoteIfListed(creador, true));
    }

    @Test
    void cuentaDeParticipante_noSePromociona() {
        User participante = new User("supa-3", "creador@epistelaris.test", UserRole.PARTICIPANT);

        assertFalse(service("creador@epistelaris.test").promoteIfListed(participante, true));
        assertEquals(UserRole.PARTICIPANT, participante.getRole());
    }
}
