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
        phaseValidator.validatePhaseOrderUnique(experiment.getId(), request.getPhaseOrder(), null);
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

        Phase savedPhase = phaseRepository.save(phase);
        return convertToDTO(savedPhase);
    }

    public List<PhaseDTO> getPhasesByExperiment(Long experimentId) {
        return phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(experimentId).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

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
        if (newOrder != phase.getPhaseOrder()) {
            phaseValidator.validatePhaseOrderUnique(experiment.getId(), newOrder, phaseId);
        }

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
                phase.getGroup() != null ? phase.getGroup().getName() : null
        );
    }
}
