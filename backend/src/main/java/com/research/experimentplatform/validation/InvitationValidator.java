package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.model.Invitation;
import com.research.experimentplatform.model.InvitationStatus;
import com.research.experimentplatform.repository.InvitationRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class InvitationValidator {

    private final InvitationRepository invitationRepository;

    public InvitationValidator(InvitationRepository invitationRepository) {
        this.invitationRepository = invitationRepository;
    }

    public void validateInvitationUsable(Invitation invitation) {
        if (invitation.getStatus() == InvitationStatus.ACCEPTED) {
            throw new ConflictException(ValidationMessages.INVITACION_YA_ACEPTADA);
        }
        if (invitation.getStatus() == InvitationStatus.DECLINED) {
            throw new BadRequestException(ValidationMessages.INVITACION_RECHAZADA);
        }
        if (invitation.getStatus() == InvitationStatus.EXPIRED) {
            throw new BadRequestException(ValidationMessages.INVITACION_EXPIRADA);
        }
        if (invitation.getExpiresAt() != null && LocalDateTime.now().isAfter(invitation.getExpiresAt())) {
            invitation.setStatus(InvitationStatus.EXPIRED);
            invitationRepository.save(invitation);
            throw new BadRequestException(ValidationMessages.INVITACION_EXPIRADA);
        }
    }
}
