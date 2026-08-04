package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.*;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.ProtocolVersionRepository;
import com.research.experimentplatform.repository.ResearchProtocolRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResearchProtocolServiceTest {

    @Mock ResearchProtocolRepository protocolRepository;
    @Mock ProtocolVersionRepository versionRepository;
    @Mock ExperimentRepository experimentRepository;
    @Mock OwnershipChecker ownershipChecker;
    @Mock ObjectMapper objectMapper;

    private ResearchProtocolService service;
    private Experiment experiment;
    private ResearchProtocol protocol;

    @BeforeEach
    void setUp() {
        service = new ResearchProtocolService(protocolRepository, versionRepository,
                experimentRepository, ownershipChecker, objectMapper);
        experiment = new Experiment();
        experiment.setId(7L);
        protocol = new ResearchProtocol();
        protocol.setId(20L);
        protocol.setExperiment(experiment);
        protocol.setCreatedBy("author");
    }

    @Test
    void createStartsWithEditableVersionOne() {
        when(experimentRepository.findById(7L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "author")).thenReturn(true);
        when(protocolRepository.existsByExperimentId(7L)).thenReturn(false);
        when(protocolRepository.save(any())).thenReturn(protocol);
        when(versionRepository.save(any())).thenAnswer(invocation -> {
            ProtocolVersion saved = invocation.getArgument(0);
            saved.setId(30L);
            return saved;
        });
        when(versionRepository.findByProtocolIdOrderByVersionNumberDesc(20L))
                .thenAnswer(invocation -> List.of(protocolVersion(30L, 1, ProtocolVersionStatus.DRAFT)));

        ResearchProtocolDTO result = service.create(7L,
                new CreateProtocolRequest("Protocolo principal", "Resumen", null), "author");

        assertEquals(1, result.versions().size());
        assertEquals(ProtocolVersionStatus.DRAFT, result.versions().getFirst().status());
        assertEquals(1, result.versions().getFirst().versionNumber());
    }

    @Test
    void frozenVersionCannotBeEdited() {
        ProtocolVersion frozen = protocolVersion(30L, 1, ProtocolVersionStatus.FROZEN);
        when(versionRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(frozen));
        when(ownershipChecker.canModify(experiment, "author")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.updateDraft(7L, 30L,
                new UpdateProtocolDraftRequest("Cambio", "Resumen", null), "author"));
        verify(versionRepository, never()).save(any());
    }

    @Test
    void freezingRequiresPrincipalInvestigatorAndRecordsActor() {
        ProtocolVersion draft = protocolVersion(30L, 1, ProtocolVersionStatus.DRAFT);
        draft.setSummary("Resumen completo");
        when(versionRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(draft));
        when(versionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ProtocolVersionDTO result = service.freeze(7L, 30L, "pi-user");

        verify(ownershipChecker).checkPrincipalInvestigator(experiment, "pi-user");
        assertEquals(ProtocolVersionStatus.FROZEN, result.status());
        assertEquals("pi-user", result.frozenBy());
        assertNotNull(result.frozenAt());
    }

    @Test
    void amendmentClonesFrozenBaseWithoutOverwritingIt() {
        ProtocolVersion base = protocolVersion(30L, 1, ProtocolVersionStatus.FROZEN);
        base.setTitle("Original");
        base.setSummary("Contenido original");
        when(versionRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(base));
        when(ownershipChecker.canModify(experiment, "editor")).thenReturn(true);
        when(versionRepository.existsByProtocolIdAndStatus(20L, ProtocolVersionStatus.DRAFT)).thenReturn(false);
        when(versionRepository.findFirstByProtocolIdOrderByVersionNumberDesc(20L)).thenReturn(Optional.of(base));
        when(versionRepository.save(any())).thenAnswer(invocation -> {
            ProtocolVersion saved = invocation.getArgument(0);
            saved.setId(31L);
            return saved;
        });

        ProtocolVersionDTO result = service.createAmendment(7L,
                new CreateProtocolAmendmentRequest(30L, "Cambio metodológico", null, null, null),
                "editor");

        assertEquals(2, result.versionNumber());
        assertEquals(30L, result.baseVersionId());
        assertEquals("Cambio metodológico", result.amendmentReason());
        assertEquals("Contenido original", result.summary());
        assertEquals(ProtocolVersionStatus.FROZEN, base.getStatus());
    }

    @Test
    void freezingAmendmentSupersedesBaseOnlyAtFreezeTime() {
        ProtocolVersion base = protocolVersion(30L, 1, ProtocolVersionStatus.FROZEN);
        base.setFrozenBy("pi-user");
        base.setFrozenAt(java.time.LocalDateTime.now());
        ProtocolVersion amendment = protocolVersion(31L, 2, ProtocolVersionStatus.DRAFT);
        amendment.setBaseVersion(base);
        amendment.setSummary("Resumen enmendado");
        when(versionRepository.findByIdForUpdate(31L)).thenReturn(Optional.of(amendment));
        when(versionRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(base));
        when(versionRepository.saveAndFlush(base)).thenReturn(base);
        when(versionRepository.save(amendment)).thenReturn(amendment);

        ProtocolVersionDTO result = service.freeze(7L, 31L, "pi-user");

        assertEquals(ProtocolVersionStatus.SUPERSEDED, base.getStatus());
        assertEquals(ProtocolVersionStatus.FROZEN, result.status());
        verify(versionRepository).saveAndFlush(base);
    }

    private ProtocolVersion protocolVersion(Long id, int number, ProtocolVersionStatus status) {
        ProtocolVersion version = new ProtocolVersion();
        version.setId(id);
        version.setProtocol(protocol);
        version.setVersionNumber(number);
        version.setStatus(status);
        version.setTitle("Protocolo");
        version.setCreatedBy("author");
        return version;
    }
}
