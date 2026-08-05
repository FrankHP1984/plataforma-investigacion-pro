package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.*;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import com.research.experimentplatform.security.OwnershipChecker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ComplianceEvaluationService {
    public static final String DISCLAIMER = "Esta matriz organiza evidencia y decisiones humanas; "
            + "no certifica automáticamente el cumplimiento de SPIRIT, CONSORT ni de ningún otro estándar.";

    private final ComplianceEvaluationRepository evaluationRepository;
    private final ComplianceItemResultRepository resultRepository;
    private final ComplianceEvidenceLinkRepository evidenceRepository;
    private final ExperimentRepository experimentRepository;
    private final ProtocolVersionRepository protocolVersionRepository;
    private final StandardDefinitionRepository standardDefinitionRepository;
    private final StandardItemRepository standardItemRepository;
    private final OwnershipChecker ownershipChecker;

    public ComplianceEvaluationService(ComplianceEvaluationRepository evaluationRepository,
                                       ComplianceItemResultRepository resultRepository,
                                       ComplianceEvidenceLinkRepository evidenceRepository,
                                       ExperimentRepository experimentRepository,
                                       ProtocolVersionRepository protocolVersionRepository,
                                       StandardDefinitionRepository standardDefinitionRepository,
                                       StandardItemRepository standardItemRepository,
                                       OwnershipChecker ownershipChecker) {
        this.evaluationRepository = evaluationRepository;
        this.resultRepository = resultRepository;
        this.evidenceRepository = evidenceRepository;
        this.experimentRepository = experimentRepository;
        this.protocolVersionRepository = protocolVersionRepository;
        this.standardDefinitionRepository = standardDefinitionRepository;
        this.standardItemRepository = standardItemRepository;
        this.ownershipChecker = ownershipChecker;
    }

    @Transactional
    public ComplianceMatrixDTO create(Long experimentId, CreateComplianceEvaluationRequest request,
                                      String supabaseId) {
        Experiment experiment = requireExperiment(experimentId);
        requireModify(experiment, supabaseId);
        ProtocolVersion protocolVersion = protocolVersionRepository.findById(request.protocolVersionId())
                .orElseThrow(() -> new ResourceNotFoundException("Protocol version not found"));
        if (!protocolVersion.getProtocol().getExperiment().getId().equals(experimentId)) {
            throw new ResourceNotFoundException("Protocol version not found for this experiment");
        }
        if (protocolVersion.getStatus() != ProtocolVersionStatus.FROZEN) {
            throw new BadRequestException("Only a FROZEN protocol version can start a compliance evaluation");
        }
        StandardDefinition definition = standardDefinitionRepository.findById(request.standardDefinitionId())
                .orElseThrow(() -> new ResourceNotFoundException("Standard definition not found"));
        if (definition.getStatus() != StandardDefinitionStatus.ACTIVE) {
            throw new BadRequestException("Only an ACTIVE standard definition can start a compliance evaluation");
        }
        if (evaluationRepository.findByProtocolVersionIdAndStandardDefinitionIdAndCurrentTrue(
                protocolVersion.getId(), definition.getId()).isPresent()) {
            throw new ConflictException("A current evaluation already exists for this protocol and standard");
        }
        List<StandardItem> standardItems = standardItemRepository
                .findByStandardDefinitionIdOrderByDisplayOrderAsc(definition.getId());
        if (standardItems.isEmpty()) {
            throw new BadRequestException("The standard definition has no items to evaluate");
        }

        ComplianceEvaluation evaluation = new ComplianceEvaluation();
        evaluation.setExperiment(experiment);
        evaluation.setProtocolVersion(protocolVersion);
        evaluation.setStandardDefinitionId(definition.getId());
        evaluation.setStandardCodeSnapshot(definition.getCode());
        evaluation.setStandardVersionSnapshot(definition.getVersion());
        evaluation.setRevisionNumber(1);
        evaluation.setCurrent(true);
        evaluation.setChangeReason("Initial evidence matrix");
        evaluation.setCreatedBy(supabaseId);
        evaluation = evaluationRepository.save(evaluation);

        for (StandardItem item : standardItems) {
            if (!item.getStandardDefinition().getId().equals(definition.getId())) {
                throw new BadRequestException("A standard item does not belong to the selected definition");
            }
            ComplianceItemResult result = new ComplianceItemResult();
            result.setEvaluation(evaluation);
            result.setStandardItemId(item.getId());
            result.setItemCodeSnapshot(item.getItemCode());
            result.setItemTitleSnapshot(item.getTitle());
            result.setRequirementSnapshot(item.getRequirementSummary());
            result.setStatus(ComplianceStatus.PENDING);
            result.setApplicabilityDecision(ApplicabilityDecision.AUTO);
            resultRepository.save(result);
        }
        return matrix(evaluation);
    }

    @Transactional(readOnly = true)
    public List<ComplianceMatrixDTO> list(Long experimentId, String supabaseId) {
        Experiment experiment = requireExperiment(experimentId);
        requireView(experiment, supabaseId);
        return evaluationRepository.findByExperimentIdOrderByCreatedAtDesc(experimentId).stream()
                .map(this::matrix).toList();
    }

    @Transactional(readOnly = true)
    public ComplianceMatrixDTO get(Long experimentId, Long evaluationId, String supabaseId) {
        Experiment experiment = requireExperiment(experimentId);
        requireView(experiment, supabaseId);
        return matrix(requireEvaluation(experimentId, evaluationId));
    }

    @Transactional
    public ComplianceMatrixDTO reviseItem(Long experimentId, Long evaluationId, Long itemResultId,
                                          ReviseComplianceItemRequest request, String supabaseId) {
        Experiment experiment = requireExperiment(experimentId);
        requireModify(experiment, supabaseId);
        ComplianceEvaluation source = requireEvaluation(experimentId, evaluationId);
        if (!source.isCurrent()) {
            throw new ConflictException("Only the current evaluation revision can be revised");
        }
        ComplianceItemResult target = resultRepository.findByIdAndEvaluationId(itemResultId, source.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Compliance item result not found"));
        validateDecision(request);
        List<ComplianceEvidenceRequest> requestedEvidence = request.evidence();
        List<ComplianceEvidenceLink> oldTargetEvidence = evidenceRepository
                .findByItemResultIdOrderByIdAsc(target.getId());
        int finalEvidenceCount = requestedEvidence == null ? oldTargetEvidence.size() : requestedEvidence.size();
        if (request.status() == ComplianceStatus.COVERED && finalEvidenceCount == 0) {
            throw new BadRequestException("COVERED requires at least one localizable evidence link");
        }

        source.setCurrent(false);
        evaluationRepository.saveAndFlush(source);

        ComplianceEvaluation revision = new ComplianceEvaluation();
        revision.setExperiment(source.getExperiment());
        revision.setProtocolVersion(source.getProtocolVersion());
        revision.setStandardDefinitionId(source.getStandardDefinitionId());
        revision.setStandardCodeSnapshot(source.getStandardCodeSnapshot());
        revision.setStandardVersionSnapshot(source.getStandardVersionSnapshot());
        revision.setRevisionNumber(source.getRevisionNumber() + 1);
        revision.setPreviousEvaluation(source);
        revision.setCurrent(true);
        revision.setChangeReason(request.changeReason().trim());
        revision.setCreatedBy(supabaseId);
        revision = evaluationRepository.save(revision);

        List<ComplianceItemResult> oldResults = resultRepository
                .findByEvaluationIdOrderByStandardItemIdAsc(source.getId());
        Map<Long, List<ComplianceEvidenceLink>> oldEvidence = evidenceRepository
                .findByItemResultEvaluationIdOrderByIdAsc(source.getId()).stream()
                .collect(Collectors.groupingBy(link -> link.getItemResult().getId()));
        for (ComplianceItemResult old : oldResults) {
            boolean changed = old.getId().equals(target.getId());
            ComplianceItemResult copy = copyResult(old, revision);
            if (changed) {
                copy.setStatus(request.status());
                copy.setApplicabilityDecision(request.applicabilityDecision());
                copy.setApplicabilityJustification(normalize(request.applicabilityJustification()));
                copy.setAssessedBy(supabaseId);
                copy.setAssessedAt(LocalDateTime.now());
            }
            copy = resultRepository.save(copy);
            if (changed && requestedEvidence != null) {
                for (ComplianceEvidenceRequest evidence : requestedEvidence) {
                    validateEvidence(evidence);
                    saveEvidence(copy, evidence.entityType(), evidence.entityId(), evidence.uri(),
                            evidence.description(), supabaseId, null);
                }
            } else {
                // La evidencia arrastrada conserva a su autor y su fecha: una revisión ajena no puede
                // reatribuirse quién aportó cada prueba ni cuándo lo hizo.
                for (ComplianceEvidenceLink evidence : oldEvidence.getOrDefault(old.getId(), List.of())) {
                    saveEvidence(copy, evidence.getEntityType(), evidence.getEntityId(), evidence.getUri(),
                            evidence.getDescription(), evidence.getCreatedBy(), evidence.getCreatedAt());
                }
            }
        }
        return matrix(revision);
    }

    @Transactional(readOnly = true)
    public String exportCsv(Long experimentId, Long evaluationId, String supabaseId) {
        ComplianceMatrixDTO value = get(experimentId, evaluationId, supabaseId);
        StringBuilder csv = new StringBuilder();
        csv.append("evaluation_revision,item_code,item_title,status,applicability,justification,evidence\n");
        for (ComplianceItemResultDTO item : value.items()) {
            String evidence = item.evidence().stream().map(this::evidenceLocator)
                    .collect(Collectors.joining(" | "));
            csv.append(value.revisionNumber()).append(',')
                    .append(csv(item.itemCode())).append(',').append(csv(item.itemTitle())).append(',')
                    .append(item.status()).append(',').append(item.applicabilityDecision()).append(',')
                    .append(csv(item.applicabilityJustification())).append(',').append(csv(evidence)).append('\n');
        }
        csv.append("# ").append(DISCLAIMER).append('\n');
        return csv.toString();
    }

    private ComplianceMatrixDTO matrix(ComplianceEvaluation evaluation) {
        List<ComplianceItemResultDTO> items = resultRepository
                .findByEvaluationIdOrderByStandardItemIdAsc(evaluation.getId()).stream()
                .map(this::itemDTO).toList();
        return new ComplianceMatrixDTO(evaluation.getId(), evaluation.getExperiment().getId(),
                evaluation.getProtocolVersion().getId(), evaluation.getStandardDefinitionId(),
                evaluation.getStandardCodeSnapshot(), evaluation.getStandardVersionSnapshot(),
                evaluation.getRevisionNumber(), evaluation.getPreviousEvaluation() == null ? null
                        : evaluation.getPreviousEvaluation().getId(), evaluation.isCurrent(),
                evaluation.getChangeReason(), evaluation.getCreatedBy(), evaluation.getCreatedAt(),
                DISCLAIMER, items);
    }

    private ComplianceItemResultDTO itemDTO(ComplianceItemResult result) {
        List<ComplianceEvidenceDTO> evidence = evidenceRepository
                .findByItemResultIdOrderByIdAsc(result.getId()).stream()
                .map(link -> new ComplianceEvidenceDTO(link.getId(), link.getEntityType(), link.getEntityId(),
                        link.getUri(), link.getDescription(), link.getCreatedBy(), link.getCreatedAt()))
                .toList();
        return new ComplianceItemResultDTO(result.getId(), result.getStandardItemId(),
                result.getItemCodeSnapshot(), result.getItemTitleSnapshot(), result.getRequirementSnapshot(),
                result.getStatus(), result.getApplicabilityDecision(), result.getApplicabilityJustification(),
                result.getAssessedBy(), result.getAssessedAt(), evidence);
    }

    private static ComplianceItemResult copyResult(ComplianceItemResult old, ComplianceEvaluation revision) {
        ComplianceItemResult copy = new ComplianceItemResult();
        copy.setEvaluation(revision);
        copy.setStandardItemId(old.getStandardItemId());
        copy.setItemCodeSnapshot(old.getItemCodeSnapshot());
        copy.setItemTitleSnapshot(old.getItemTitleSnapshot());
        copy.setRequirementSnapshot(old.getRequirementSnapshot());
        copy.setStatus(old.getStatus());
        copy.setApplicabilityDecision(old.getApplicabilityDecision());
        copy.setApplicabilityJustification(old.getApplicabilityJustification());
        copy.setAssessedBy(old.getAssessedBy());
        copy.setAssessedAt(old.getAssessedAt());
        return copy;
    }

    private void saveEvidence(ComplianceItemResult result, String entityType, String entityId,
                              String uri, String description, String createdBy, LocalDateTime createdAt) {
        ComplianceEvidenceLink link = new ComplianceEvidenceLink();
        link.setItemResult(result);
        link.setEntityType(normalize(entityType));
        link.setEntityId(normalize(entityId));
        link.setUri(normalize(uri));
        link.setDescription(normalize(description));
        link.setCreatedBy(createdBy);
        link.setCreatedAt(createdAt);
        evidenceRepository.save(link);
    }

    private static void validateDecision(ReviseComplianceItemRequest request) {
        boolean manualOutcome = request.status() == ComplianceStatus.NOT_APPLICABLE
                || request.status() == ComplianceStatus.NOT_EVALUABLE;
        if (manualOutcome && request.applicabilityDecision() != ApplicabilityDecision.MANUAL) {
            throw new BadRequestException("NOT_APPLICABLE and NOT_EVALUABLE require a MANUAL decision");
        }
        if (request.applicabilityDecision() == ApplicabilityDecision.MANUAL
                && normalize(request.applicabilityJustification()) == null) {
            throw new BadRequestException("A MANUAL applicability decision requires justification");
        }
        if (request.applicabilityDecision() == ApplicabilityDecision.AUTO
                && normalize(request.applicabilityJustification()) != null) {
            throw new BadRequestException("AUTO applicability cannot carry a manual justification");
        }
        if (request.evidence() != null) request.evidence().forEach(ComplianceEvaluationService::validateEvidence);
    }

    private static void validateEvidence(ComplianceEvidenceRequest evidence) {
        if (evidence == null) throw new BadRequestException("Evidence entries cannot be null");
        boolean entityLocated = normalize(evidence.entityType()) != null && normalize(evidence.entityId()) != null;
        boolean partialEntity = (normalize(evidence.entityType()) == null) != (normalize(evidence.entityId()) == null);
        if (partialEntity) throw new BadRequestException("Evidence entityType and entityId must be provided together");
        if (!entityLocated && normalize(evidence.uri()) == null) {
            throw new BadRequestException("Evidence requires a URI or an entityType/entityId locator");
        }
    }

    private ComplianceEvaluation requireEvaluation(Long experimentId, Long evaluationId) {
        return evaluationRepository.findByIdAndExperimentId(evaluationId, experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Compliance evaluation not found"));
    }

    private Experiment requireExperiment(Long experimentId) {
        return experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
    }

    private void requireView(Experiment experiment, String supabaseId) {
        if (!ownershipChecker.canView(experiment, supabaseId))
            throw new ForbiddenException("You do not have permission to view this compliance matrix");
    }

    private void requireModify(Experiment experiment, String supabaseId) {
        if (!ownershipChecker.canModify(experiment, supabaseId))
            throw new ForbiddenException("You do not have permission to modify this compliance matrix");
    }

    private String evidenceLocator(ComplianceEvidenceDTO evidence) {
        if (evidence.uri() != null) return evidence.uri();
        return evidence.entityType() + ":" + evidence.entityId();
    }

    private static String csv(String value) {
        if (value == null) return "";
        // La matriz se abre en hojas de cálculo: un valor que empiece por un carácter de fórmula se
        // neutraliza para que la evidencia se lea como texto y no se ejecute.
        String escaped = value.replace("\"", "\"\"");
        if (!escaped.isEmpty() && "=+-@\t\r".indexOf(escaped.charAt(0)) >= 0) escaped = "'" + escaped;
        return '"' + escaped + '"';
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
