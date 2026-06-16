package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.model.Invitation;
import com.research.experimentplatform.model.InvitationStatus;
import com.research.experimentplatform.repository.InvitationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvitationValidatorTest {

    @Mock
    private InvitationRepository invitationRepository;

    private InvitationValidator invitationValidator() {
        return new InvitationValidator(invitationRepository);
    }

    @Test
    void invitacionAceptada_lanzaConflict() {
        Invitation invitation = new Invitation(null, "a@test.com", null, LocalDateTime.now().plusDays(7));
        invitation.setStatus(InvitationStatus.ACCEPTED);

        assertThrows(ConflictException.class, () -> invitationValidator().validateInvitationUsable(invitation));
    }

    @Test
    void invitacionRechazada_lanzaBadRequest() {
        Invitation invitation = new Invitation(null, "a@test.com", null, LocalDateTime.now().plusDays(7));
        invitation.setStatus(InvitationStatus.DECLINED);

        assertThrows(BadRequestException.class, () -> invitationValidator().validateInvitationUsable(invitation));
    }

    @Test
    void invitacionYaMarcadaExpirada_lanzaBadRequest() {
        Invitation invitation = new Invitation(null, "a@test.com", null, LocalDateTime.now().plusDays(7));
        invitation.setStatus(InvitationStatus.EXPIRED);

        assertThrows(BadRequestException.class, () -> invitationValidator().validateInvitationUsable(invitation));
    }

    @Test
    void invitacionConFechaExpirada_seMarcaExpiradaYLanzaBadRequest() {
        Invitation invitation = new Invitation(null, "a@test.com", null, LocalDateTime.now().minusDays(1));
        invitation.setStatus(InvitationStatus.PENDING);
        when(invitationRepository.save(any(Invitation.class))).thenAnswer(i -> i.getArgument(0));

        assertThrows(BadRequestException.class, () -> invitationValidator().validateInvitationUsable(invitation));
    }

    @Test
    void invitacionPendienteYVigente_noLanza() {
        Invitation invitation = new Invitation(null, "a@test.com", null, LocalDateTime.now().plusDays(7));
        invitation.setStatus(InvitationStatus.PENDING);

        assertDoesNotThrow(() -> invitationValidator().validateInvitationUsable(invitation));
    }
}
