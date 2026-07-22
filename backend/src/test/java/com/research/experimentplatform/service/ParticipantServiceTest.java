package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ParticipantDTO;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.Participant;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.ParticipantRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ParticipantServiceTest {

    @Mock
    private ParticipantRepository participantRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OwnershipChecker ownershipChecker;

    @InjectMocks
    private ParticipantService participantService;

    private Participant participante;

    @BeforeEach
    void setUp() {
        User user = new User("supa-part", "part@test.com", UserRole.PARTICIPANT);
        user.setId(2L);
        participante = new Participant(user);
        participante.setId(7L);
    }

    // --- getParticipant: IDOR fix ---

    @Test
    void getParticipant_researcherConRelacion_devuelveDTO() {
        doNothing().when(ownershipChecker).checkParticipantOwnership(7L, "supa-dueno");
        when(participantRepository.findById(7L)).thenReturn(Optional.of(participante));

        ParticipantDTO dto = participantService.getParticipant(7L, "supa-dueno", false);

        assertEquals(7L, dto.getId());
        verify(ownershipChecker).checkParticipantOwnership(7L, "supa-dueno");
    }

    @Test
    void getParticipant_researcherSinRelacion_lanzaForbiddenYNoConsultaRepositorio() {
        doThrow(new ForbiddenException("You don't have permission to view this participant"))
                .when(ownershipChecker).checkParticipantOwnership(7L, "supa-otro");

        assertThrows(ForbiddenException.class,
                () -> participantService.getParticipant(7L, "supa-otro", false));

        verify(participantRepository, never()).findById(7L);
    }

    @Test
    void getParticipant_comoAdmin_saltaElCheckDeOwnership() {
        when(participantRepository.findById(7L)).thenReturn(Optional.of(participante));

        assertDoesNotThrow(() -> participantService.getParticipant(7L, "supa-admin", true));

        verify(ownershipChecker, never()).checkParticipantOwnership(7L, "supa-admin");
    }

    @Test
    void getParticipant_noExiste_lanzaResourceNotFound() {
        doNothing().when(ownershipChecker).checkParticipantOwnership(99L, "supa-dueno");
        when(participantRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> participantService.getParticipant(99L, "supa-dueno", false));
    }
}
