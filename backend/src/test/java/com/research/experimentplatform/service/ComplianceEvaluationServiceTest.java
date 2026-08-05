package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.*;
import com.research.experimentplatform.exception.BadRequestException;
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

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ComplianceEvaluationServiceTest {
    @Mock ComplianceEvaluationRepository evaluationRepository;
    @Mock ComplianceItemResultRepository resultRepository;
    @Mock ComplianceEvidenceLinkRepository evidenceRepository;
    @Mock ExperimentRepository experimentRepository;
    @Mock ProtocolVersionRepository protocolVersionRepository;
    @Mock StandardDefinitionRepository standardDefinitionRepository;
    @Mock StandardItemRepository standardItemRepository;
    @Mock OwnershipChecker ownershipChecker;

    private ComplianceEvaluationService service;
    private Experiment experiment;
    private ProtocolVersion protocolVersion;
    private StandardDefinition definition;

    @BeforeEach
    void setUp() {
        service = new ComplianceEvaluationService(evaluationRepository, resultRepository, evidenceRepository,
                experimentRepository, protocolVersionRepository, standardDefinitionRepository,
                standardItemRepository, ownershipChecker);
        experiment = new Experiment();
        experiment.setId(7L);
        ResearchProtocol protocol = new ResearchProtocol();
        protocol.setExperiment(experiment);
        protocolVersion = new ProtocolVersion();
        protocolVersion.setId(12L);
        protocolVersion.setProtocol(protocol);
        protocolVersion.setStatus(ProtocolVersionStatus.FROZEN);
        definition = new StandardDefinition();
        definition.setId(20L);
        definition.setCode("SPIRIT");
        definition.setVersion("2025");
        definition.setStatus(StandardDefinitionStatus.ACTIVE);
        when(experimentRepository.findById(7L)).thenReturn(Optional.of(experiment));
    }

    @Test
    void createsPendingSnapshotOnlyForFrozenProtocolAndActiveStandard() {
        when(ownershipChecker.canModify(experiment, "editor")).thenReturn(true);
        when(protocolVersionRepository.findById(12L)).thenReturn(Optional.of(protocolVersion));
        when(standardDefinitionRepository.findById(20L)).thenReturn(Optional.of(definition));
        StandardItem item = item(31L, definition, "SPIRIT-5", "Roles", "Describe roles");
        when(standardItemRepository.findByStandardDefinitionIdOrderByDisplayOrderAsc(20L))
                .thenReturn(List.of(item));
        when(evaluationRepository.save(any())).thenAnswer(invocation -> {
            ComplianceEvaluation value = invocation.getArgument(0); value.setId(40L); return value;
        });
        when(resultRepository.findByEvaluationIdOrderByStandardItemIdAsc(40L)).thenReturn(List.of());

        var matrix = service.create(7L, new CreateComplianceEvaluationRequest(12L, 20L), "editor");

        assertEquals(1, matrix.revisionNumber());
        assertTrue(matrix.assessmentDisclaimer().contains("no certifica"));
        verify(resultRepository).save(argThat(result -> result.getStandardItemId().equals(31L)
                && result.getStatus() == ComplianceStatus.PENDING
                && result.getApplicabilityDecision() == ApplicabilityDecision.AUTO
                && result.getItemCodeSnapshot().equals("SPIRIT-5")));
    }

    @Test
    void rejectsDraftProtocolAndDoesNotCreateEvaluation() {
        when(ownershipChecker.canModify(experiment, "editor")).thenReturn(true);
        protocolVersion.setStatus(ProtocolVersionStatus.DRAFT);
        when(protocolVersionRepository.findById(12L)).thenReturn(Optional.of(protocolVersion));

        assertThrows(BadRequestException.class,
                () -> service.create(7L, new CreateComplianceEvaluationRequest(12L, 20L), "editor"));
        verifyNoInteractions(standardDefinitionRepository);
        verify(evaluationRepository, never()).save(any());
    }

    @Test
    void viewerCanReadButCannotCreate() {
        when(ownershipChecker.canView(experiment, "viewer")).thenReturn(true);
        when(evaluationRepository.findByExperimentIdOrderByCreatedAtDesc(7L)).thenReturn(List.of());
        assertTrue(service.list(7L, "viewer").isEmpty());

        when(ownershipChecker.canModify(experiment, "viewer")).thenReturn(false);
        assertThrows(ForbiddenException.class,
                () -> service.create(7L, new CreateComplianceEvaluationRequest(12L, 20L), "viewer"));
    }

    @Test
    void revisingItemCreatesNewRevisionAndKeepsOldResultImmutable() {
        when(ownershipChecker.canModify(experiment, "editor")).thenReturn(true);
        ComplianceEvaluation oldEvaluation = evaluation(50L, true, 1);
        ComplianceItemResult oldResult = result(60L, oldEvaluation, ComplianceStatus.PENDING);
        when(evaluationRepository.findByIdAndExperimentId(50L, 7L)).thenReturn(Optional.of(oldEvaluation));
        when(resultRepository.findByIdAndEvaluationId(60L, 50L)).thenReturn(Optional.of(oldResult));
        when(evidenceRepository.findByItemResultIdOrderByIdAsc(60L)).thenReturn(List.of());
        when(resultRepository.findByEvaluationIdOrderByStandardItemIdAsc(50L)).thenReturn(List.of(oldResult));
        when(evidenceRepository.findByItemResultEvaluationIdOrderByIdAsc(50L)).thenReturn(List.of());
        when(evaluationRepository.save(any())).thenAnswer(invocation -> {
            ComplianceEvaluation value = invocation.getArgument(0);
            if (value.getId() == null) value.setId(51L);
            return value;
        });
        AtomicLong resultIds = new AtomicLong(70L);
        when(resultRepository.save(any())).thenAnswer(invocation -> {
            ComplianceItemResult value = invocation.getArgument(0);
            if (value.getId() == null) value.setId(resultIds.getAndIncrement());
            return value;
        });
        when(resultRepository.findByEvaluationIdOrderByStandardItemIdAsc(51L)).thenReturn(List.of());

        var request = new ReviseComplianceItemRequest(ComplianceStatus.COVERED,
                ApplicabilityDecision.MANUAL, "Revisión humana", "Se añadió evidencia",
                List.of(new ComplianceEvidenceRequest("ProtocolVersion", "12", null, "Sección 5")));
        var revised = service.reviseItem(7L, 50L, 60L, request, "editor");

        assertFalse(oldEvaluation.isCurrent());
        assertEquals(ComplianceStatus.PENDING, oldResult.getStatus(), "the historical result must not be mutated");
        assertEquals(2, revised.revisionNumber());
        assertEquals(50L, revised.previousEvaluationId());
        verify(resultRepository).save(argThat(copy -> copy != oldResult
                && copy.getStatus() == ComplianceStatus.COVERED
                && copy.getItemCodeSnapshot().equals(oldResult.getItemCodeSnapshot())));
        verify(evidenceRepository).save(argThat(link -> "ProtocolVersion".equals(link.getEntityType())
                && "12".equals(link.getEntityId())));
    }

    @Test
    void rejectsRevisionOfHistoricalEvaluation() {
        when(ownershipChecker.canModify(experiment, "editor")).thenReturn(true);
        ComplianceEvaluation historical = evaluation(50L, false, 1);
        when(evaluationRepository.findByIdAndExperimentId(50L, 7L)).thenReturn(Optional.of(historical));
        var request = new ReviseComplianceItemRequest(ComplianceStatus.PENDING,
                ApplicabilityDecision.AUTO, null, "retry", null);

        assertThrows(ConflictException.class,
                () -> service.reviseItem(7L, 50L, 60L, request, "editor"));
        verify(resultRepository, never()).save(any());
    }

    @Test
    void validatesManualApplicabilityAndLocalizableEvidence() {
        ComplianceEvaluation current = evaluation(50L, true, 1);
        ComplianceItemResult oldResult = result(60L, current, ComplianceStatus.PENDING);
        when(ownershipChecker.canModify(experiment, "editor")).thenReturn(true);
        when(evaluationRepository.findByIdAndExperimentId(50L, 7L)).thenReturn(Optional.of(current));
        when(resultRepository.findByIdAndEvaluationId(60L, 50L)).thenReturn(Optional.of(oldResult));

        var automaticNA = new ReviseComplianceItemRequest(ComplianceStatus.NOT_APPLICABLE,
                ApplicabilityDecision.AUTO, null, "Not applicable", List.of());
        assertThrows(BadRequestException.class,
                () -> service.reviseItem(7L, 50L, 60L, automaticNA, "editor"));

        var brokenEvidence = new ReviseComplianceItemRequest(ComplianceStatus.COVERED,
                ApplicabilityDecision.MANUAL, "Reviewed", "Evidence", List.of(
                new ComplianceEvidenceRequest("ProtocolVersion", null, null, "missing id")));
        assertThrows(BadRequestException.class,
                () -> service.reviseItem(7L, 50L, 60L, brokenEvidence, "editor"));
        verify(evaluationRepository, never()).saveAndFlush(any());
    }

    private ComplianceEvaluation evaluation(Long id, boolean current, int revision) {
        ComplianceEvaluation value = new ComplianceEvaluation();
        value.setId(id); value.setExperiment(experiment); value.setProtocolVersion(protocolVersion);
        value.setStandardDefinitionId(20L); value.setRevisionNumber(revision); value.setCurrent(current);
        value.setStandardCodeSnapshot("SPIRIT"); value.setStandardVersionSnapshot("2025");
        value.setCreatedBy("author");
        return value;
    }

    private static ComplianceItemResult result(Long id, ComplianceEvaluation evaluation, ComplianceStatus status) {
        ComplianceItemResult value = new ComplianceItemResult();
        value.setId(id); value.setEvaluation(evaluation); value.setStandardItemId(31L);
        value.setItemCodeSnapshot("SPIRIT-5"); value.setItemTitleSnapshot("Roles");
        value.setRequirementSnapshot("Describe roles"); value.setStatus(status);
        value.setApplicabilityDecision(ApplicabilityDecision.AUTO);
        return value;
    }

    private static StandardItem item(Long id, StandardDefinition definition, String code,
                                     String title, String requirement) {
        StandardItem value = new StandardItem();
        value.setId(id); value.setStandardDefinition(definition); value.setItemCode(code);
        value.setTitle(title); value.setRequirementSummary(requirement);
        return value;
    }
}
