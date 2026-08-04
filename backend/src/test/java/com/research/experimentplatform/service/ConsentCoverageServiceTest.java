package com.research.experimentplatform.service;

import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.ConsentAcceptanceRepository;
import com.research.experimentplatform.repository.ConsentDocumentVersionRepository;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConsentCoverageServiceTest {

    @Mock ExperimentRepository experimentRepository;
    @Mock EnrollmentRepository enrollmentRepository;
    @Mock ConsentDocumentVersionRepository versionRepository;
    @Mock ConsentAcceptanceRepository acceptanceRepository;
    @Mock OwnershipChecker ownershipChecker;

    @Test
    void reportsExactCurrentVersionCoverageAndPendingEnrollments() {
        Experiment experiment = new Experiment(); experiment.setId(5L);
        User ana = new User("ana", "ana@example.test", UserRole.PARTICIPANT);
        ana.setFirstName("Ana"); ana.setId(1L);
        User luis = new User("luis", "luis@example.test", UserRole.PARTICIPANT);
        luis.setFirstName("Luis"); luis.setId(2L);
        Participant p1 = new Participant(ana); p1.setId(10L);
        Participant p2 = new Participant(luis); p2.setId(11L);
        Enrollment e1 = new Enrollment(p1, experiment, EnrollmentStatus.ACTIVE); e1.setId(20L);
        Enrollment e2 = new Enrollment(p2, experiment, EnrollmentStatus.ACTIVE); e2.setId(21L);
        ConsentDocumentVersion current = new ConsentDocumentVersion();
        current.setId(30L); current.setVersionNumber(2); current.setRequiresReconsent(true);
        ConsentAcceptance accepted = new ConsentAcceptance();
        accepted.setEnrollment(e1); accepted.setConsentVersion(current);

        when(experimentRepository.findById(5L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canView(experiment, "researcher")).thenReturn(true);
        when(versionRepository.findFirstByExperimentIdAndStatus(5L, ConsentVersionStatus.CURRENT))
                .thenReturn(Optional.of(current));
        when(enrollmentRepository.findForConsentCoverage(5L)).thenReturn(List.of(e1, e2));
        when(acceptanceRepository.findForExperimentWithVersion(5L)).thenReturn(List.of(accepted));

        ConsentCoverageService service = new ConsentCoverageService(experimentRepository,
                enrollmentRepository, versionRepository, acceptanceRepository, ownershipChecker);
        var result = service.getCoverage(5L, "researcher");

        assertEquals(2, result.totalEnrollments());
        assertEquals(1, result.acceptedCurrentVersion());
        assertEquals(1, result.pendingCurrentVersion());
        assertFalse(result.enrollments().get(1).currentVersionAccepted());
        assertEquals("Luis", result.enrollments().get(1).participantName());
    }
}
