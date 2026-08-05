package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.EthicsReviewRecordRequest;
import com.research.experimentplatform.dto.PublishConsentVersionRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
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
class ProtocolDocumentLinkServiceTest {
    @Mock ConsentDocumentVersionRepository consentRepository;
    @Mock ConsentAcceptanceRepository acceptanceRepository;
    @Mock ExperimentRepository experimentRepository;
    @Mock ProtocolVersionRepository protocolVersionRepository;
    @Mock EthicsReviewRecordRepository ethicsRepository;
    @Mock OwnershipChecker ownershipChecker;

    private ConsentDocumentService consentService;
    private EthicsReviewService ethicsService;
    private Experiment experiment;

    @BeforeEach
    void setUp() {
        consentService = new ConsentDocumentService(consentRepository, acceptanceRepository,
                experimentRepository, protocolVersionRepository, ownershipChecker);
        ethicsService = new EthicsReviewService(ethicsRepository, experimentRepository,
                consentRepository, protocolVersionRepository, ownershipChecker);
        experiment = new Experiment();
        experiment.setId(7L);
        experiment.setStatus(ExperimentStatus.DRAFT);
        lenient().when(experimentRepository.findById(7L)).thenReturn(Optional.of(experiment));
        lenient().when(ownershipChecker.canModify(experiment, "actor")).thenReturn(true);
    }

    @Test
    void consentPublicationPersistsAndReturnsFrozenProtocolReference() {
        ProtocolVersion frozen = protocol(50L, experiment, ProtocolVersionStatus.FROZEN);
        when(protocolVersionRepository.findById(50L)).thenReturn(Optional.of(frozen));
        when(consentRepository.findFirstByExperimentIdOrderByVersionNumberDesc(7L))
                .thenReturn(Optional.empty());
        when(consentRepository.findFirstByExperimentIdAndStatus(7L, ConsentVersionStatus.CURRENT))
                .thenReturn(Optional.empty());
        when(consentRepository.save(any())).thenAnswer(invocation -> {
            ConsentDocumentVersion value = invocation.getArgument(0);
            value.setId(60L);
            return value;
        });

        var result = consentService.publish(7L,
                new PublishConsentVersionRequest(50L, "Consent", "Full text", null, false), "actor");

        assertEquals(50L, result.protocolVersionId());
        assertEquals(2, result.protocolVersionNumber());
        assertEquals(ProtocolVersionStatus.FROZEN, result.protocolVersionStatus());
        verify(consentRepository).save(argThat(value -> value.getProtocolVersion() == frozen));
    }

    @Test
    void consentRejectsDraftMissingAndCrossExperimentProtocolReferences() {
        when(protocolVersionRepository.findById(51L))
                .thenReturn(Optional.of(protocol(51L, experiment, ProtocolVersionStatus.DRAFT)));
        assertThrows(BadRequestException.class, () -> consentService.publish(7L,
                new PublishConsentVersionRequest(51L, "Consent", "Text", null, false), "actor"));

        assertThrows(BadRequestException.class, () -> consentService.publish(7L,
                new PublishConsentVersionRequest(999L, "Consent", "Text", null, false), "actor"));

        Experiment other = new Experiment();
        other.setId(8L);
        when(protocolVersionRepository.findById(52L))
                .thenReturn(Optional.of(protocol(52L, other, ProtocolVersionStatus.FROZEN)));
        assertThrows(BadRequestException.class, () -> consentService.publish(7L,
                new PublishConsentVersionRequest(52L, "Consent", "Text", null, false), "actor"));
        verify(consentRepository, never()).save(any());
    }

    @Test
    void legacyConsentHistoryIsReadableWithoutInventedProtocolLink() {
        when(ownershipChecker.canView(experiment, "viewer")).thenReturn(true);
        ConsentDocumentVersion legacy = new ConsentDocumentVersion();
        legacy.setId(1L);
        legacy.setExperiment(experiment);
        legacy.setVersionNumber(1);
        legacy.setTitle("Legacy");
        legacy.setContent("text");
        legacy.setStatus(ConsentVersionStatus.SUPERSEDED);
        when(consentRepository.findByExperimentIdOrderByVersionNumberDesc(7L)).thenReturn(List.of(legacy));

        var result = consentService.getHistory(7L, "viewer").getFirst();

        assertNull(result.protocolVersionId());
        assertNull(result.protocolVersionStatus());
    }

    @Test
    void ethicsDecisionRequiresAndPersistsFrozenProtocolReference() {
        ProtocolVersion frozen = protocol(50L, experiment, ProtocolVersionStatus.FROZEN);
        when(protocolVersionRepository.findById(50L)).thenReturn(Optional.of(frozen));
        when(ethicsRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = ethicsService.record(7L, ethicsRequest(50L, EthicsReviewStatus.APPROVED), "actor");

        assertEquals(50L, result.protocolVersionId());
        assertEquals("Protocol v2", result.protocolVersionTitle());
        verify(ethicsRepository).save(argThat(value -> value.getProtocolVersion() == frozen));
    }

    @Test
    void ethicsPendingMayBeUnlinkedAndLegacyHistoryRemainsReadable() {
        when(ethicsRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var pending = ethicsService.record(7L, ethicsRequest(null, EthicsReviewStatus.PENDING), "actor");
        assertNull(pending.protocolVersionId());

        when(ownershipChecker.canView(experiment, "viewer")).thenReturn(true);
        EthicsReviewRecord legacy = new EthicsReviewRecord();
        legacy.setExperiment(experiment);
        legacy.setStatus(EthicsReviewStatus.APPROVED);
        legacy.setRecordedBy("legacy");
        when(ethicsRepository.findByExperimentIdOrderByRecordedAtDescIdDesc(7L)).thenReturn(List.of(legacy));
        assertNull(ethicsService.list(7L, "viewer").getFirst().protocolVersionId());
    }

    @Test
    void ethicsDecisionRejectsMissingDraftAndCrossExperimentReferences() {
        assertThrows(BadRequestException.class,
                () -> ethicsService.record(7L, ethicsRequest(null, EthicsReviewStatus.APPROVED), "actor"));

        when(protocolVersionRepository.findById(51L))
                .thenReturn(Optional.of(protocol(51L, experiment, ProtocolVersionStatus.DRAFT)));
        assertThrows(BadRequestException.class,
                () -> ethicsService.record(7L, ethicsRequest(51L, EthicsReviewStatus.APPROVED), "actor"));

        Experiment other = new Experiment();
        other.setId(8L);
        when(protocolVersionRepository.findById(52L))
                .thenReturn(Optional.of(protocol(52L, other, ProtocolVersionStatus.FROZEN)));
        assertThrows(BadRequestException.class,
                () -> ethicsService.record(7L, ethicsRequest(52L, EthicsReviewStatus.APPROVED), "actor"));
        verify(ethicsRepository, never()).save(any());
    }

    private EthicsReviewRecordRequest ethicsRequest(Long protocolVersionId, EthicsReviewStatus status) {
        if (status == EthicsReviewStatus.PENDING) {
            return new EthicsReviewRecordRequest(protocolVersionId, "Committee", status, null,
                    LocalDate.now(), null, null, null, null, null, null);
        }
        return new EthicsReviewRecordRequest(protocolVersionId, "Committee", status, "REF-1",
                LocalDate.now().minusDays(2), LocalDate.now().minusDays(1), null,
                null, null, null, "doc://evidence");
    }

    private ProtocolVersion protocol(Long id, Experiment owner, ProtocolVersionStatus status) {
        ResearchProtocol protocol = new ResearchProtocol();
        protocol.setExperiment(owner);
        ProtocolVersion version = new ProtocolVersion();
        version.setId(id);
        version.setProtocol(protocol);
        version.setVersionNumber(2);
        version.setTitle("Protocol v2");
        version.setStatus(status);
        return version;
    }
}
