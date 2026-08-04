package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.*;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.ExperimentValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class MixedDesignService {
    private final ExperimentRepository experimentRepository;
    private final GroupRepository groupRepository;
    private final PhaseRepository phaseRepository;
    private final DesignFactorRepository factorRepository;
    private final MixedDesignConfigRepository configRepository;
    private final StudyEventRepository eventRepository;
    private final EnrollmentStudyEventRepository assignmentRepository;
    private final OwnershipChecker ownershipChecker;
    private final ExperimentValidator experimentValidator;

    public MixedDesignService(ExperimentRepository experimentRepository, GroupRepository groupRepository,
                              PhaseRepository phaseRepository, DesignFactorRepository factorRepository,
                              MixedDesignConfigRepository configRepository, StudyEventRepository eventRepository,
                              EnrollmentStudyEventRepository assignmentRepository,
                              OwnershipChecker ownershipChecker, ExperimentValidator experimentValidator) {
        this.experimentRepository = experimentRepository;
        this.groupRepository = groupRepository;
        this.phaseRepository = phaseRepository;
        this.factorRepository = factorRepository;
        this.configRepository = configRepository;
        this.eventRepository = eventRepository;
        this.assignmentRepository = assignmentRepository;
        this.ownershipChecker = ownershipChecker;
        this.experimentValidator = experimentValidator;
    }

    @Transactional
    public MixedDesignDTO configure(Long experimentId, ConfigureMixedDesignRequest request, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }
        experimentValidator.validateStructureEditable(experiment);
        if (experiment.getDesignType() != DesignType.MIXED_SUBJECTS) {
            throw new BadRequestException("Mixed design configuration requires MIXED_SUBJECTS");
        }

        List<Group> groups = groupRepository.findByExperimentId(experimentId);
        List<Phase> phases = phaseRepository.findByExperimentIdOrderByPhaseOrderAscIdAsc(experimentId);
        if (groups.size() < 2) throw new BadRequestException("A mixed design requires at least two groups");
        if (phases.isEmpty()) throw new BadRequestException("Create at least one measurement phase first");
        validateLevelCodes(request.withinLevels());

        clearPreviousConfiguration(experimentId, groups);

        DesignFactor between = new DesignFactor();
        between.setExperiment(experiment);
        between.setName(request.betweenFactorName().trim());
        between.setScope(FactorScope.BETWEEN_SUBJECTS);
        between.setRole(FactorRole.TREATMENT);
        between.setFactorOrder(1);
        int order = 1;
        for (Group group : groups) {
            FactorLevel level = level(between, group.getName(), "GROUP_" + group.getId(), order++);
            between.getLevels().add(level);
        }
        between = factorRepository.saveAndFlush(between);
        for (int i = 0; i < groups.size(); i++) groups.get(i).setFactorLevel(between.getLevels().get(i));
        groupRepository.saveAll(groups);

        DesignFactor within = new DesignFactor();
        within.setExperiment(experiment);
        within.setName(request.withinFactorName().trim());
        within.setScope(FactorScope.WITHIN_SUBJECTS);
        within.setRole(FactorRole.CONDITION);
        within.setFactorOrder(2);
        order = 1;
        for (MixedFactorLevelRequest requested : request.withinLevels()) {
            within.getLevels().add(level(within, requested.name().trim(), normalizeCode(requested.code()), order++));
        }
        within = factorRepository.saveAndFlush(within);

        MixedDesignConfig config = new MixedDesignConfig();
        config.setExperiment(experiment);
        config.setBetweenFactor(between);
        config.setWithinFactor(within);
        config.setSequenceMethod(request.sequenceMethod());
        config.setSeed(request.seed());
        config.setBalanceWithinGroup(true);
        config = configRepository.save(config);

        List<StudyEvent> events = new ArrayList<>();
        for (Phase phase : phases) {
            for (FactorLevel condition : within.getLevels()) {
                StudyEvent event = new StudyEvent();
                event.setExperiment(experiment);
                event.setPhase(phase);
                event.setWithinLevel(condition);
                event.setEventKey("P" + phase.getId() + "_" + condition.getCode());
                event.setEventOrder(phase.getPhaseOrder() * 100 + condition.getLevelOrder());
                events.add(event);
            }
        }
        eventRepository.saveAll(events);
        return toDTO(config, groups, events);
    }

    @Transactional(readOnly = true)
    public MixedDesignDTO get(Long experimentId) {
        MixedDesignConfig config = configRepository.findByExperimentId(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Mixed design configuration not found"));
        return toDTO(config, groupRepository.findByExperimentId(experimentId),
                eventRepository.findByExperimentIdOrderByEventOrderAscIdAsc(experimentId));
    }

    @Transactional(readOnly = true)
    public List<ParticipantStudyEventDTO> getEnrollmentEvents(Long enrollmentId) {
        return assignmentRepository.findByEnrollmentIdOrderBySequenceOrderAsc(enrollmentId).stream()
                .map(a -> {
                    StudyEvent e = a.getStudyEvent();
                    Phase p = e.getPhase();
                    return new ParticipantStudyEventDTO(a.getId(), e.getId(), a.getSequenceOrder(),
                            a.getSequenceVariant(), p.getId(), p.getName(), p.getPhaseOrder(),
                            p.getMeasurementKey(), e.getWithinLevel().getName(), e.getWithinLevel().getCode(),
                            p.getStartDate(), p.getEndDate());
                }).toList();
    }

    private void clearPreviousConfiguration(Long experimentId, List<Group> groups) {
        groups.forEach(g -> g.setFactorLevel(null));
        groupRepository.saveAll(groups);
        groupRepository.flush();
        eventRepository.deleteByExperimentId(experimentId);
        eventRepository.flush();
        configRepository.deleteByExperimentId(experimentId);
        configRepository.flush();
        factorRepository.deleteByExperimentId(experimentId);
        factorRepository.flush();
    }

    private FactorLevel level(DesignFactor factor, String name, String code, int order) {
        FactorLevel level = new FactorLevel();
        level.setFactor(factor);
        level.setName(name);
        level.setCode(code);
        level.setLevelOrder(order);
        return level;
    }

    private void validateLevelCodes(List<MixedFactorLevelRequest> levels) {
        Set<String> codes = new HashSet<>();
        for (MixedFactorLevelRequest level : levels) {
            if (!codes.add(normalizeCode(level.code()))) {
                throw new BadRequestException("Within-subject condition codes must be unique");
            }
        }
    }

    private String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_-]", "_");
    }

    private MixedDesignDTO toDTO(MixedDesignConfig config, List<Group> groups, List<StudyEvent> events) {
        Map<Long, Long> groupByLevel = new HashMap<>();
        for (Group group : groups) if (group.getFactorLevel() != null) {
            groupByLevel.put(group.getFactorLevel().getId(), group.getId());
        }
        return new MixedDesignDTO(config.getExperiment().getId(), config.getSequenceMethod(), config.getSeed(),
                config.isBalanceWithinGroup(), factorDTO(config.getBetweenFactor(), groupByLevel),
                factorDTO(config.getWithinFactor(), Map.of()), events.stream().map(this::eventDTO).toList());
    }

    private DesignFactorDTO factorDTO(DesignFactor factor, Map<Long, Long> groupByLevel) {
        return new DesignFactorDTO(factor.getId(), factor.getName(), factor.getScope(), factor.getRole(),
                factor.getFactorOrder(), factor.getLevels().stream()
                .map(l -> new FactorLevelDTO(l.getId(), l.getName(), l.getCode(), l.getLevelOrder(),
                        groupByLevel.get(l.getId()))).toList());
    }

    private StudyEventDTO eventDTO(StudyEvent event) {
        Phase phase = event.getPhase();
        return new StudyEventDTO(event.getId(), event.getEventKey(), event.getEventOrder(), phase.getId(),
                phase.getName(), phase.getPhaseOrder(), phase.getMeasurementKey(),
                phase.getGroup() != null ? phase.getGroup().getId() : null,
                phase.getGroup() != null ? phase.getGroup().getName() : null,
                event.getWithinLevel().getId(), event.getWithinLevel().getName(),
                event.getWithinLevel().getCode());
    }
}
