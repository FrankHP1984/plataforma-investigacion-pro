package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CreatePhaseRequest;
import com.research.experimentplatform.dto.PhaseDTO;
import com.research.experimentplatform.dto.UpdatePhaseRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.GroupRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.ExperimentValidator;
import com.research.experimentplatform.validation.PhaseValidator;
import com.research.experimentplatform.validation.designtype.DesignTypeRulesRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.LinkedHashSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PhaseService {

    private final PhaseRepository phaseRepository;
    private final ExperimentRepository experimentRepository;
    private final GroupRepository groupRepository;
    private final QuestionRepository questionRepository;
    private final OwnershipChecker ownershipChecker;
    private final PhaseValidator phaseValidator;
    private final ExperimentValidator experimentValidator;
    private final DesignTypeRulesRegistry designTypeRulesRegistry;

    public PhaseService(PhaseRepository phaseRepository, ExperimentRepository experimentRepository,
                        GroupRepository groupRepository, QuestionRepository questionRepository,
                        OwnershipChecker ownershipChecker, PhaseValidator phaseValidator,
                        ExperimentValidator experimentValidator, DesignTypeRulesRegistry designTypeRulesRegistry) {
        this.phaseRepository = phaseRepository;
        this.experimentRepository = experimentRepository;
        this.groupRepository = groupRepository;
        this.questionRepository = questionRepository;
        this.ownershipChecker = ownershipChecker;
        this.phaseValidator = phaseValidator;
        this.experimentValidator = experimentValidator;
        this.designTypeRulesRegistry = designTypeRulesRegistry;
    }

    private boolean usesSingleTimeline(Experiment experiment) {
        if (experiment.getDesignType() == null) return false;
        return designTypeRulesRegistry.get(experiment.getDesignType()).usesSingleTimeline();
    }

    private boolean requiresPhaseEndDate(Experiment experiment) {
        if (experiment.getDesignType() == null) return false;
        return designTypeRulesRegistry.get(experiment.getDesignType()).requiresPhaseEndDate();
    }

    @Transactional
    public PhaseDTO createPhase(Long experimentId, CreatePhaseRequest request, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));

        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }

        Group group = null;
        if (request.getGroupId() != null) {
            group = groupRepository.findById(request.getGroupId())
                    .orElseThrow(() -> new ResourceNotFoundException("Group not found"));
            if (!group.getExperiment().getId().equals(experimentId)) {
                throw new BadRequestException("Group does not belong to this experiment");
            }
        }

        boolean singleTimeline = usesSingleTimeline(experiment);

        experimentValidator.validateStructureEditable(experiment);
        phaseValidator.validatePhaseDates(request.getStartDate(), request.getEndDate());
        phaseValidator.validatePhaseEndDateRequired(request.getEndDate(), requiresPhaseEndDate(experiment));
        phaseValidator.validateOpenEndedOnlyIfLast(experiment.getId(), request.getPhaseOrder(),
                request.getEndDate(), null, singleTimeline);
        phaseValidator.validatePhaseWithinExperimentRange(experiment, request.getStartDate(), request.getEndDate());
        phaseValidator.validatePhaseOrderUnique(experiment.getId(), request.getPhaseOrder(), null, group);
        phaseValidator.validateNoOverlap(experiment.getId(), request.getStartDate(), request.getEndDate(), null, group,
                request.getPhaseOrder(), singleTimeline);
        phaseValidator.validateChronologicalOrder(experiment.getId(), request.getName(), request.getPhaseOrder(),
                request.getStartDate(), null, group != null ? group.getId() : null, singleTimeline);

        Phase phase = new Phase();
        phase.setName(request.getName());
        phase.setPhaseOrder(request.getPhaseOrder());
        phase.setStartDate(request.getStartDate());
        phase.setEndDate(request.getEndDate());
        phase.setExperiment(experiment);
        phase.setGroup(group);
        phase.setMeasurementRole(request.getMeasurementRole());
        phase.setMeasurementKey(normalizeMeasurementKey(request.getMeasurementKey()));
        validateMeasurementSlot(experiment, null, group, phase.getMeasurementKey());
        phase.setPrerequisites(resolveAndValidatePrerequisites(experiment, null, group,
                request.getPhaseOrder(), request.getPrerequisitePhaseIds()));

        Phase savedPhase = phaseRepository.save(phase);
        return convertToDTO(savedPhase);
    }

    @Transactional(readOnly = true)
    public List<PhaseDTO> getPhasesByExperiment(Long experimentId) {
        return phaseRepository.findByExperimentIdOrderByPhaseOrderAscIdAsc(experimentId).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PhaseDTO getPhase(Long id) {
        Phase phase = phaseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Phase not found"));
        return convertToDTO(phase);
    }

    @Transactional
    public PhaseDTO updatePhase(Long phaseId, UpdatePhaseRequest request, String supabaseId) {
        Phase phase = phaseRepository.findById(phaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Phase not found"));

        if (!ownershipChecker.canModify(phase.getExperiment(), supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }

        Experiment experiment = phase.getExperiment();

        Group effectiveGroup = phase.getGroup();
        if (request.isClearGroup()) {
            effectiveGroup = null;
        } else if (request.getGroupId() != null) {
            effectiveGroup = groupRepository.findById(request.getGroupId())
                    .orElseThrow(() -> new ResourceNotFoundException("Group not found"));
            if (!effectiveGroup.getExperiment().getId().equals(phase.getExperiment().getId())) {
                throw new BadRequestException("Group does not belong to this experiment");
            }
        }

        boolean singleTimeline = usesSingleTimeline(experiment);

        experimentValidator.validateStructureEditable(experiment);
        phaseValidator.validatePhaseDates(request.getStartDate(), request.getEndDate());
        phaseValidator.validatePhaseEndDateRequired(request.getEndDate(), requiresPhaseEndDate(experiment));
        phaseValidator.validatePhaseWithinExperimentRange(experiment, request.getStartDate(), request.getEndDate());

        int newOrder = request.getPhaseOrder() != null ? request.getPhaseOrder() : phase.getPhaseOrder();
        phaseValidator.validatePhaseOrderUnique(experiment.getId(), newOrder, phaseId, effectiveGroup);

        phaseValidator.validateOpenEndedOnlyIfLast(experiment.getId(), newOrder, request.getEndDate(),
                phaseId, singleTimeline);
        phaseValidator.validateNoOverlap(experiment.getId(), request.getStartDate(), request.getEndDate(), phaseId,
                effectiveGroup, newOrder, singleTimeline);
        phaseValidator.validateChronologicalOrder(experiment.getId(), request.getName(), newOrder,
                request.getStartDate(), phaseId, effectiveGroup != null ? effectiveGroup.getId() : null,
                singleTimeline);

        phase.setName(request.getName());
        phase.setPhaseOrder(newOrder);
        phase.setStartDate(request.getStartDate());
        phase.setEndDate(request.getEndDate());
        phase.setGroup(effectiveGroup);
        if (request.isClearMeasurementRole()) phase.setMeasurementRole(null);
        else if (request.getMeasurementRole() != null) phase.setMeasurementRole(request.getMeasurementRole());
        if (request.isClearMeasurementKey()) phase.setMeasurementKey(null);
        else if (request.getMeasurementKey() != null) phase.setMeasurementKey(normalizeMeasurementKey(request.getMeasurementKey()));
        validateMeasurementSlot(experiment, phaseId, effectiveGroup, phase.getMeasurementKey());
        if (request.getPrerequisitePhaseIds() != null) {
            phase.setPrerequisites(resolveAndValidatePrerequisites(experiment, phase, effectiveGroup,
                    newOrder, request.getPrerequisitePhaseIds()));
        } else {
            validateExistingPrerequisites(phase, effectiveGroup, newOrder);
        }
        validateIncomingDependencyOrders(experiment, phase, newOrder);

        return convertToDTO(phaseRepository.save(phase));
    }

    @Transactional
    public void deletePhase(Long id, String supabaseId) {
        Phase phase = phaseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Phase not found"));
        if (!ownershipChecker.canModify(phase.getExperiment(), supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }
        experimentValidator.validateStructureEditable(phase.getExperiment());
        phaseRepository.delete(phase);
    }

    public PhaseDTO convertToDTO(Phase phase) {
        return new PhaseDTO(
                phase.getId(),
                phase.getName(),
                phase.getPhaseOrder(),
                phase.getStartDate(),
                phase.getEndDate(),
                phase.getExperiment().getId(),
                questionRepository.countByPhaseId(phase.getId()),
                phase.getGroup() != null ? phase.getGroup().getId() : null,
                phase.getGroup() != null ? phase.getGroup().getName() : null,
                phase.getMeasurementRole(),
                phase.getMeasurementKey(),
                phase.getPrerequisites().stream().map(Phase::getId).toList()
        );
    }

    private String normalizeMeasurementKey(String key) {
        if (key == null) return null;
        String normalized = key.trim();
        return normalized.isEmpty() ? null : normalized.toUpperCase(Locale.ROOT);
    }

    private void validateMeasurementSlot(Experiment experiment, Long excludePhaseId, Group group, String key) {
        if (key == null) return;
        Long groupId = group != null ? group.getId() : null;
        boolean duplicate = phaseRepository.findByExperimentId(experiment.getId()).stream()
                .filter(p -> excludePhaseId == null || !p.getId().equals(excludePhaseId))
                .filter(p -> p.getMeasurementKey() != null && p.getMeasurementKey().equalsIgnoreCase(key))
                .anyMatch(p -> {
                    Long existingGroupId = p.getGroup() != null ? p.getGroup().getId() : null;
                    return java.util.Objects.equals(groupId, existingGroupId);
                });
        if (duplicate) {
            throw new BadRequestException(com.research.experimentplatform.validation.ValidationMessages.MEDICION_DUPLICADA_EN_GRUPO);
        }
    }

    private Set<Phase> resolveAndValidatePrerequisites(Experiment experiment, Phase target, Group targetGroup,
                                                        Integer targetOrder, List<Long> requestedIds) {
        List<Long> ids = requestedIds == null ? List.of() : requestedIds;
        if (new HashSet<>(ids).size() != ids.size()) {
            throw new BadRequestException(com.research.experimentplatform.validation.ValidationMessages.DEPENDENCIA_FASE_DUPLICADA);
        }
        Set<Phase> result = new LinkedHashSet<>();
        for (Long id : ids) {
            if (target != null && target.getId().equals(id)) {
                throw new BadRequestException(com.research.experimentplatform.validation.ValidationMessages.DEPENDENCIA_FASE_PROPIA);
            }
            Phase prerequisite = phaseRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Prerequisite phase not found"));
            validatePrerequisiteCompatibility(experiment, targetGroup, targetOrder, prerequisite);
            if (target != null && reaches(prerequisite, target.getId(), new HashSet<>())) {
                throw new BadRequestException(com.research.experimentplatform.validation.ValidationMessages.DEPENDENCIA_CICLICA);
            }
            result.add(prerequisite);
        }
        return result;
    }

    private void validateExistingPrerequisites(Phase phase, Group effectiveGroup, Integer targetOrder) {
        for (Phase prerequisite : phase.getPrerequisites()) {
            validatePrerequisiteCompatibility(phase.getExperiment(), effectiveGroup, targetOrder, prerequisite);
        }
    }

    private void validatePrerequisiteCompatibility(Experiment experiment, Group targetGroup,
                                                    Integer targetOrder, Phase prerequisite) {
        if (!prerequisite.getExperiment().getId().equals(experiment.getId())) {
            throw new BadRequestException(com.research.experimentplatform.validation.ValidationMessages.DEPENDENCIA_OTRO_EXPERIMENTO);
        }
        Long targetGroupId = targetGroup != null ? targetGroup.getId() : null;
        Long prerequisiteGroupId = prerequisite.getGroup() != null ? prerequisite.getGroup().getId() : null;
        if ((targetGroupId == null && prerequisiteGroupId != null)
                || (targetGroupId != null && prerequisiteGroupId != null && !targetGroupId.equals(prerequisiteGroupId))) {
            throw new BadRequestException(com.research.experimentplatform.validation.ValidationMessages.DEPENDENCIA_GRUPO_INCOMPATIBLE);
        }
        if (prerequisite.getPhaseOrder() >= targetOrder) {
            throw new BadRequestException(com.research.experimentplatform.validation.ValidationMessages.DEPENDENCIA_ORDEN_INVALIDO);
        }
    }

    private boolean reaches(Phase current, Long targetId, Set<Long> visited) {
        if (current.getId().equals(targetId)) return true;
        if (!visited.add(current.getId())) return false;
        return current.getPrerequisites().stream().anyMatch(p -> reaches(p, targetId, visited));
    }

    private void validateIncomingDependencyOrders(Experiment experiment, Phase phase, Integer newOrder) {
        for (Phase candidate : phaseRepository.findByExperimentId(experiment.getId())) {
            if (candidate.getId().equals(phase.getId())) continue;
            boolean dependsOnPhase = candidate.getPrerequisites().stream()
                    .anyMatch(p -> p.getId().equals(phase.getId()));
            if (dependsOnPhase && newOrder >= candidate.getPhaseOrder()) {
                throw new BadRequestException(com.research.experimentplatform.validation.ValidationMessages.DEPENDENCIA_ORDEN_INVALIDO);
            }
        }
    }
}
