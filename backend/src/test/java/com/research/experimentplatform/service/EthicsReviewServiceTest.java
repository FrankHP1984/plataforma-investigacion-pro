package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.EthicsReviewRecordRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.model.EthicsReviewRecord;
import com.research.experimentplatform.model.EthicsReviewStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.repository.ConsentDocumentVersionRepository;
import com.research.experimentplatform.repository.EthicsReviewRecordRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.ProtocolVersionRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EthicsReviewServiceTest {
    @Mock EthicsReviewRecordRepository reviewRepository;
    @Mock ExperimentRepository experimentRepository;
    @Mock ConsentDocumentVersionRepository consentVersionRepository;
    @Mock ProtocolVersionRepository protocolVersionRepository;
    @Mock OwnershipChecker ownershipChecker;

    private EthicsReviewService service;
    private Experiment experiment;

    @BeforeEach
    void setUp() {
        service = new EthicsReviewService(reviewRepository, experimentRepository,
                consentVersionRepository, protocolVersionRepository, ownershipChecker);
        experiment = new Experiment();
        experiment.setId(7L);
        when(experimentRepository.findById(7L)).thenReturn(Optional.of(experiment));
        lenient().when(protocolVersionRepository.findById(50L))
                .thenReturn(Optional.of(frozenProtocolVersion()));
    }

    @Test
    void viewerCanReadImmutableHistory() {
        EthicsReviewRecord record = new EthicsReviewRecord();
        record.setId(1L);
        record.setExperiment(experiment);
        record.setStatus(EthicsReviewStatus.PENDING);
        record.setRecordedBy("researcher");
        when(ownershipChecker.canView(experiment, "viewer")).thenReturn(true);
        when(reviewRepository.findByExperimentIdOrderByRecordedAtDescIdDesc(7L))
                .thenReturn(List.of(record));

        var result = service.list(7L, "viewer");

        assertEquals(1, result.size());
        assertFalse(result.getFirst().decisionClaim());
        assertTrue(result.getFirst().evidenceDisclaimer().contains("no concede"));
    }

    @Test
    void collaboratorCanRecordPendingSubmission() {
        when(ownershipChecker.canModify(experiment, "collaborator")).thenReturn(true);
        when(reviewRepository.save(any())).thenAnswer(invocation -> {
            EthicsReviewRecord record = invocation.getArgument(0);
            record.setId(2L);
            return record;
        });
        var request = request(EthicsReviewStatus.PENDING, "Comité universitario", null,
                LocalDate.now(), null, null, null, null, null);

        var result = service.record(7L, request, "collaborator");

        assertEquals(EthicsReviewStatus.PENDING, result.status());
        assertFalse(result.decisionClaim());
        verify(ownershipChecker, never()).checkPrincipalInvestigator(any(), any());
    }

    @Test
    void finalDecisionRequiresPrincipalInvestigator() {
        when(ownershipChecker.canModify(experiment, "collaborator")).thenReturn(true);
        doThrow(new ForbiddenException("PI only"))
                .when(ownershipChecker).checkPrincipalInvestigator(experiment, "collaborator");
        var request = approvedRequest(null);

        assertThrows(ForbiddenException.class,
                () -> service.record(7L, request, "collaborator"));
        verifyNoInteractions(reviewRepository);
    }

    @Test
    void approvedDecisionStoresExternalEvidenceAndKnownConsentVersion() {
        when(ownershipChecker.canModify(experiment, "pi")).thenReturn(true);
        when(consentVersionRepository.existsByExperimentIdAndVersionNumber(7L, 3)).thenReturn(true);
        when(reviewRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.record(7L, approvedRequest(3), "pi");

        assertTrue(result.decisionClaim());
        assertEquals(3, result.approvedConsentVersionNumber());
        assertEquals("CEI-2026-44", result.externalReference());
        verify(ownershipChecker).checkPrincipalInvestigator(experiment, "pi");
    }

    @Test
    void approvedDecisionRejectsMissingEvidenceReference() {
        when(ownershipChecker.canModify(experiment, "pi")).thenReturn(true);
        var request = request(EthicsReviewStatus.APPROVED, "CEI", "REF-1",
                LocalDate.now().minusDays(2), LocalDate.now().minusDays(1), null,
                null, null, null);

        assertThrows(BadRequestException.class, () -> service.record(7L, request, "pi"));
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void notRequiredNeedsJustificationAndPrincipalInvestigator() {
        when(ownershipChecker.canModify(experiment, "pi")).thenReturn(true);
        var request = request(EthicsReviewStatus.NOT_REQUIRED_JUSTIFIED, null, null,
                null, null, null, null, "  ", null);

        assertThrows(BadRequestException.class, () -> service.record(7L, request, "pi"));
        verify(ownershipChecker).checkPrincipalInvestigator(experiment, "pi");
    }

    @Test
    void rejectsImpossibleTimelineAndExpiredApproval() {
        when(ownershipChecker.canModify(experiment, "pi")).thenReturn(true);
        var reversed = request(EthicsReviewStatus.APPROVED, "CEI", "REF",
                LocalDate.now().minusDays(1), LocalDate.now().minusDays(2), null,
                null, null, "doc://ref");
        assertThrows(BadRequestException.class, () -> service.record(7L, reversed, "pi"));

        var stale = request(EthicsReviewStatus.APPROVED, "CEI", "REF",
                LocalDate.now().minusDays(5), LocalDate.now().minusDays(4), LocalDate.now().minusDays(1),
                null, null, "doc://ref");
        assertThrows(BadRequestException.class, () -> service.record(7L, stale, "pi"));
    }

    private EthicsReviewRecordRequest approvedRequest(Integer consentVersion) {
        return request(EthicsReviewStatus.APPROVED, "Comité de Ética de la Universidad", "CEI-2026-44",
                LocalDate.now().minusDays(5), LocalDate.now().minusDays(2), LocalDate.now().plusYears(1),
                consentVersion, null, "https://evidence.example/CEI-2026-44");
    }

    private EthicsReviewRecordRequest request(EthicsReviewStatus status, String body, String externalReference,
                                              LocalDate submitted, LocalDate decision, LocalDate expires,
                                              Integer consentVersion, String justification, String evidence) {
        return new EthicsReviewRecordRequest(status == EthicsReviewStatus.PENDING ? null : 50L,
                body, status, externalReference, submitted, decision, expires,
                consentVersion, justification, null, evidence);
    }

    private com.research.experimentplatform.model.ProtocolVersion frozenProtocolVersion() {
        var protocol = new com.research.experimentplatform.model.ResearchProtocol();
        protocol.setExperiment(experiment);
        var version = new com.research.experimentplatform.model.ProtocolVersion();
        version.setId(50L);
        version.setProtocol(protocol);
        version.setVersionNumber(1);
        version.setTitle("Protocol");
        version.setStatus(com.research.experimentplatform.model.ProtocolVersionStatus.FROZEN);
        return version;
    }
}
