package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ConsentVersionDTO;
import com.research.experimentplatform.dto.PublishConsentVersionRequest;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.ConsentAcceptanceRepository;
import com.research.experimentplatform.repository.ConsentDocumentVersionRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.ProtocolVersionRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConsentDocumentServiceTest {

    @Mock ConsentDocumentVersionRepository versionRepository;
    @Mock ConsentAcceptanceRepository acceptanceRepository;
    @Mock ExperimentRepository experimentRepository;
    @Mock ProtocolVersionRepository protocolVersionRepository;
    @Mock OwnershipChecker ownershipChecker;

    private ConsentDocumentService service;
    private Experiment experiment;

    @BeforeEach
    void setUp() {
        service = new ConsentDocumentService(versionRepository, acceptanceRepository,
                experimentRepository, protocolVersionRepository, ownershipChecker);
        experiment = new Experiment();
        experiment.setId(3L);
        experiment.setStatus(ExperimentStatus.DRAFT);
    }

    @Test
    void publishCreatesImmutableVersionWithDigest() {
        when(experimentRepository.findById(3L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "researcher")).thenReturn(true);
        ProtocolVersion protocolVersion = frozenProtocolVersion(30L);
        when(protocolVersionRepository.findById(30L)).thenReturn(Optional.of(protocolVersion));
        when(versionRepository.findFirstByExperimentIdOrderByVersionNumberDesc(3L))
                .thenReturn(Optional.empty());
        when(versionRepository.findFirstByExperimentIdAndStatus(3L, ConsentVersionStatus.CURRENT))
                .thenReturn(Optional.empty());
        when(versionRepository.save(any())).thenAnswer(invocation -> {
            ConsentDocumentVersion version = invocation.getArgument(0);
            version.setId(10L);
            return version;
        });

        ConsentVersionDTO result = service.publish(3L,
                new PublishConsentVersionRequest(30L, "Consentimiento", "Acepto participar", null, false),
                "researcher");

        assertEquals(1, result.versionNumber());
        assertEquals(64, result.contentSha256().length());
        assertEquals(ConsentVersionStatus.CURRENT, result.status());
        assertEquals(30L, result.protocolVersionId());
        assertEquals("Acepto participar", experiment.getConsentText());
    }

    @Test
    void legacyEditorPublishesWithoutFrozenProtocol() {
        when(versionRepository.findFirstByExperimentIdOrderByVersionNumberDesc(3L))
                .thenReturn(Optional.empty());
        when(protocolVersionRepository.findFirstByProtocolExperimentIdAndStatusOrderByVersionNumberDesc(
                3L, ProtocolVersionStatus.FROZEN)).thenReturn(Optional.empty());
        when(versionRepository.findFirstByExperimentIdAndStatus(3L, ConsentVersionStatus.CURRENT))
                .thenReturn(Optional.empty());
        when(versionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertDoesNotThrow(() -> service.syncFromLegacyEditor(experiment, "Acepto participar", "researcher"));

        ArgumentCaptor<ConsentDocumentVersion> saved = ArgumentCaptor.forClass(ConsentDocumentVersion.class);
        verify(versionRepository).save(saved.capture());
        assertNull(saved.getValue().getProtocolVersion());
    }

    @Test
    void legacyEditorLinksTheMostRecentFrozenProtocol() {
        ProtocolVersion newest = frozenProtocolVersion(31L);
        newest.setVersionNumber(2);
        when(versionRepository.findFirstByExperimentIdOrderByVersionNumberDesc(3L))
                .thenReturn(Optional.empty());
        when(protocolVersionRepository.findFirstByProtocolExperimentIdAndStatusOrderByVersionNumberDesc(
                3L, ProtocolVersionStatus.FROZEN)).thenReturn(Optional.of(newest));
        when(versionRepository.findFirstByExperimentIdAndStatus(3L, ConsentVersionStatus.CURRENT))
                .thenReturn(Optional.empty());
        when(versionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.syncFromLegacyEditor(experiment, "Acepto participar", "researcher");

        ArgumentCaptor<ConsentDocumentVersion> saved = ArgumentCaptor.forClass(ConsentDocumentVersion.class);
        verify(versionRepository).save(saved.capture());
        assertEquals(31L, saved.getValue().getProtocolVersion().getId());
    }

    @Test
    void resolveRejectsEnrollmentWithoutAgreement() {
        ConsentDocumentVersion version = new ConsentDocumentVersion();
        version.setId(10L);
        when(versionRepository.findFirstByExperimentIdAndStatus(3L, ConsentVersionStatus.CURRENT))
                .thenReturn(Optional.of(version));

        assertThrows(ForbiddenException.class,
                () -> service.resolveForAcceptance(experiment, false));
    }

    @Test
    void recordAcceptanceCopiesDocumentDigest() {
        ConsentDocumentVersion version = new ConsentDocumentVersion();
        version.setId(10L);
        version.setVersionNumber(2);
        version.setContentSha256("a".repeat(64));
        Enrollment enrollment = new Enrollment();
        enrollment.setId(20L);
        when(acceptanceRepository.existsByEnrollmentIdAndConsentVersionId(20L, 10L)).thenReturn(false);
        when(acceptanceRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.recordAcceptance(enrollment, version);

        assertEquals("a".repeat(64), result.acceptedContentSha256());
        assertEquals(ConsentAcceptanceMethod.PLATFORM_CHECKBOX, result.method());
        verify(acceptanceRepository).save(any(ConsentAcceptance.class));
    }

    private ProtocolVersion frozenProtocolVersion(Long id) {
        ResearchProtocol protocol = new ResearchProtocol();
        protocol.setExperiment(experiment);
        ProtocolVersion version = new ProtocolVersion();
        version.setId(id);
        version.setProtocol(protocol);
        version.setVersionNumber(1);
        version.setTitle("Protocol");
        version.setStatus(ProtocolVersionStatus.FROZEN);
        return version;
    }
}
