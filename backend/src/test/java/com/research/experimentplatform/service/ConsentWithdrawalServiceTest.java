package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ConsentWithdrawalDTO;
import com.research.experimentplatform.dto.WithdrawConsentRequest;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import com.research.experimentplatform.security.OwnershipChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConsentWithdrawalServiceTest {
    @Mock ConsentWithdrawalRepository withdrawalRepository;
    @Mock ConsentAcceptanceRepository acceptanceRepository;
    @Mock EnrollmentRepository enrollmentRepository;
    @Mock UserRepository userRepository;
    @Mock ParticipantRepository participantRepository;
    @Mock ExperimentRepository experimentRepository;
    @Mock OwnershipChecker ownershipChecker;

    private ConsentWithdrawalService service;
    private Enrollment enrollment;
    private ConsentAcceptance acceptance;

    @BeforeEach
    void setUp() {
        service = new ConsentWithdrawalService(withdrawalRepository, acceptanceRepository,
                enrollmentRepository, userRepository, participantRepository, experimentRepository,
                ownershipChecker);
        User user = new User("participant-user", "participant@example.test", UserRole.PARTICIPANT);
        user.setId(5L);
        Participant participant = new Participant(user);
        participant.setId(7L);
        Experiment experiment = new Experiment();
        experiment.setId(11L);
        enrollment = new Enrollment(participant, experiment, EnrollmentStatus.ACTIVE);
        enrollment.setId(13L);

        ConsentDocumentVersion version = new ConsentDocumentVersion();
        version.setId(17L);
        version.setVersionNumber(2);
        acceptance = new ConsentAcceptance();
        acceptance.setId(19L);
        acceptance.setEnrollment(enrollment);
        acceptance.setConsentVersion(version);
    }

    @Test
    void ownParticipantCreatesImmutableDeclarationAndClosesFutureParticipation() {
        arrangeOwnParticipant();
        when(withdrawalRepository.findByEnrollmentId(13L)).thenReturn(Optional.empty());
        when(acceptanceRepository.findFirstByEnrollmentIdOrderByAcceptedAtDesc(13L))
                .thenReturn(Optional.of(acceptance));
        when(withdrawalRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ConsentWithdrawalDTO result = service.withdraw(13L, new WithdrawConsentRequest(
                ConsentDataDispositionDeclaration.REQUEST_DELETION_REVIEW, " Solicito revisión "),
                "participant-user");

        assertEquals(ConsentDataDispositionDeclaration.REQUEST_DELETION_REVIEW,
                result.dataDispositionDeclaration());
        assertEquals("Solicito revisión", result.reason());
        assertFalse(result.automaticDataDeletionPerformed());
        assertTrue(result.requiresHumanOrLegalReview());
        assertEquals(EnrollmentStatus.WITHDRAWN, enrollment.getStatus());
        verify(enrollmentRepository).save(enrollment);
    }

    @Test
    void differentParticipantCannotWithdrawForeignEnrollment() {
        when(enrollmentRepository.findById(13L)).thenReturn(Optional.of(enrollment));
        User other = new User("other", "other@example.test", UserRole.PARTICIPANT);
        other.setId(25L);
        Participant otherParticipant = new Participant(other);
        otherParticipant.setId(26L);
        when(userRepository.findBySupabaseId("other")).thenReturn(Optional.of(other));
        when(participantRepository.findByUserId(25L)).thenReturn(Optional.of(otherParticipant));

        assertThrows(ForbiddenException.class, () -> service.withdraw(13L,
                new WithdrawConsentRequest(ConsentDataDispositionDeclaration.STOP_FUTURE_USE, null), "other"));
        verifyNoInteractions(acceptanceRepository, withdrawalRepository);
    }

    @Test
    void exactRetryIsIdempotentButCannotRewriteDeclaration() {
        arrangeOwnParticipant();
        ConsentWithdrawal existing = new ConsentWithdrawal(enrollment, acceptance,
                ConsentDataDispositionDeclaration.RETAIN_AS_PER_PROTOCOL, null,
                java.time.LocalDateTime.now(), "participant-user");
        when(withdrawalRepository.findByEnrollmentId(13L)).thenReturn(Optional.of(existing));

        ConsentWithdrawalDTO retry = service.withdraw(13L, new WithdrawConsentRequest(
                ConsentDataDispositionDeclaration.RETAIN_AS_PER_PROTOCOL, null), "participant-user");
        assertEquals(ConsentDataDispositionDeclaration.RETAIN_AS_PER_PROTOCOL,
                retry.dataDispositionDeclaration());
        verify(withdrawalRepository, never()).saveAndFlush(any());

        assertThrows(ConflictException.class, () -> service.withdraw(13L,
                new WithdrawConsentRequest(ConsentDataDispositionDeclaration.STOP_FUTURE_USE, null),
                "participant-user"));
    }

    @Test
    void completedStudyKeepsCompletedStatusWhileRecordingWithdrawal() {
        enrollment.setStatus(EnrollmentStatus.COMPLETED);
        arrangeOwnParticipant();
        when(withdrawalRepository.findByEnrollmentId(13L)).thenReturn(Optional.empty());
        when(acceptanceRepository.findFirstByEnrollmentIdOrderByAcceptedAtDesc(13L))
                .thenReturn(Optional.of(acceptance));
        when(withdrawalRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.withdraw(13L, new WithdrawConsentRequest(
                ConsentDataDispositionDeclaration.STOP_FUTURE_USE, null), "participant-user");

        assertEquals(EnrollmentStatus.COMPLETED, enrollment.getStatus());
        verify(enrollmentRepository, never()).save(enrollment);
    }

    private void arrangeOwnParticipant() {
        when(enrollmentRepository.findById(13L)).thenReturn(Optional.of(enrollment));
        User user = enrollment.getParticipant().getUser();
        when(userRepository.findBySupabaseId("participant-user")).thenReturn(Optional.of(user));
        when(participantRepository.findByUserId(user.getId()))
                .thenReturn(Optional.of(enrollment.getParticipant()));
    }
}
