package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import com.research.experimentplatform.service.CounterbalanceSequenceGenerator;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class MixedSubjectsRules implements DesignTypeRules {
    private final GroupRepository groupRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final MixedDesignConfigRepository configRepository;
    private final StudyEventRepository eventRepository;
    private final EnrollmentStudyEventRepository assignmentRepository;
    private final QuestionRepository questionRepository;
    private final ResponseRepository responseRepository;
    private final CounterbalanceSequenceGenerator sequenceGenerator;

    public MixedSubjectsRules(GroupRepository groupRepository, EnrollmentRepository enrollmentRepository,
                              MixedDesignConfigRepository configRepository, StudyEventRepository eventRepository,
                              EnrollmentStudyEventRepository assignmentRepository,
                              QuestionRepository questionRepository, ResponseRepository responseRepository,
                              CounterbalanceSequenceGenerator sequenceGenerator) {
        this.groupRepository = groupRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.configRepository = configRepository;
        this.eventRepository = eventRepository;
        this.assignmentRepository = assignmentRepository;
        this.questionRepository = questionRepository;
        this.responseRepository = responseRepository;
        this.sequenceGenerator = sequenceGenerator;
    }

    @Override
    public DesignType type() { return DesignType.MIXED_SUBJECTS; }

    @Override
    public boolean isTimeGated() { return true; }

    @Override
    public void validateStructureForActivation(Experiment experiment, List<Phase> phases, List<Group> groups) {
        if (groups.size() < 2) throw new BadRequestException("Un diseno mixto requiere al menos dos grupos");
        if (phases.isEmpty()) throw new BadRequestException("Un diseno mixto requiere al menos una fase de medicion");
        MixedDesignConfig config = configRepository.findByExperimentId(experiment.getId())
                .orElseThrow(() -> new BadRequestException("Configura los factores del diseno mixto antes de activarlo"));
        if (config.getWithinFactor().getLevels().size() < 2) {
            throw new BadRequestException("El factor intra-sujeto requiere al menos dos condiciones");
        }
        if (groups.stream().anyMatch(g -> g.getFactorLevel() == null)) {
            throw new BadRequestException("Todos los grupos deben estar vinculados al factor entre sujetos");
        }
        List<StudyEvent> events = eventRepository.findByExperimentIdOrderByEventOrderAscIdAsc(experiment.getId());
        int expected = phases.size() * config.getWithinFactor().getLevels().size();
        if (events.size() != expected) {
            throw new BadRequestException("La matriz fase x condicion esta incompleta; vuelve a guardar la configuracion mixta");
        }
    }

    @Override
    public void validateGroupAccess(Phase phase, Enrollment enrollment) {
        if (phase.getGroup() == null) return;
        if (enrollment.getGroup() == null || !phase.getGroup().getId().equals(enrollment.getGroup().getId())) {
            throw new BadRequestException(ValidationMessages.FASE_NO_PERTENECE_AL_GRUPO);
        }
    }

    @Override
    public void onParticipantEnrolled(Enrollment enrollment) {
        Experiment experiment = enrollment.getExperiment();
        MixedDesignConfig config = configRepository.findByExperimentId(experiment.getId())
                .orElseThrow(() -> new BadRequestException("Mixed design is not configured"));
        List<Enrollment> existing = enrollmentRepository.findByExperimentId(experiment.getId());
        if (enrollment.getGroup() == null) enrollment.setGroup(selectBalancedGroup(experiment, existing, config));

        List<FactorLevel> levels = config.getWithinFactor().getLevels();
        List<List<Integer>> sequences = sequenceGenerator.generate(levels.size(), config.getSequenceMethod(), config.getSeed());
        long inGroup = existing.stream().filter(e -> e.getGroup() != null
                && e.getGroup().getId().equals(enrollment.getGroup().getId())).count();
        int variant = (int) (inGroup % sequences.size());
        List<Integer> selected = sequences.get(variant);
        Map<Long, Integer> levelIndex = new HashMap<>();
        for (int i = 0; i < levels.size(); i++) levelIndex.put(levels.get(i).getId(), i);

        List<StudyEvent> accessible = eventRepository
                .findByExperimentIdOrderByEventOrderAscIdAsc(experiment.getId()).stream()
                .filter(e -> e.getPhase().getGroup() == null
                        || e.getPhase().getGroup().getId().equals(enrollment.getGroup().getId()))
                .toList();
        Map<Long, List<StudyEvent>> byPhase = accessible.stream().collect(Collectors.groupingBy(
                e -> e.getPhase().getId(), LinkedHashMap::new, Collectors.toList()));
        int sequenceOrder = 1;
        for (List<StudyEvent> phaseEvents : byPhase.values()) {
            Map<Integer, StudyEvent> byLevelIndex = phaseEvents.stream().collect(Collectors.toMap(
                    e -> levelIndex.get(e.getWithinLevel().getId()), Function.identity()));
            for (Integer index : selected) {
                StudyEvent event = byLevelIndex.get(index);
                if (event == null) continue;
                EnrollmentStudyEvent assignment = new EnrollmentStudyEvent();
                assignment.setEnrollment(enrollment);
                assignment.setStudyEvent(event);
                assignment.setSequenceOrder(sequenceOrder++);
                assignment.setSequenceVariant(variant);
                enrollment.getStudyEventAssignments().add(assignment);
            }
        }
    }

    @Override
    public void validateStudyEvent(Enrollment enrollment, StudyEvent event, Long enrollmentId) {
        EnrollmentStudyEvent current = assignmentRepository
                .findByEnrollmentIdAndStudyEventId(enrollmentId, event.getId())
                .orElseThrow(() -> new BadRequestException("Este evento no forma parte de la secuencia asignada"));
        if (!event.getExperiment().getId().equals(enrollment.getExperiment().getId())) {
            throw new BadRequestException("El evento no pertenece a este experimento");
        }
        if (current.getSequenceOrder() <= 1) return;
        List<EnrollmentStudyEvent> assignments = assignmentRepository.findByEnrollmentIdOrderBySequenceOrderAsc(enrollmentId);
        EnrollmentStudyEvent previous = assignments.stream()
                .filter(a -> a.getSequenceOrder() == current.getSequenceOrder() - 1).findFirst().orElse(null);
        if (previous != null && !eventComplete(enrollmentId, previous.getStudyEvent())) {
            throw new BadRequestException(ValidationMessages.condicionAnteriorIncompleta(
                    previous.getStudyEvent().getWithinLevel().getName()));
        }
    }

    @Override
    public void validateCompletion(Enrollment enrollment) {
        for (EnrollmentStudyEvent assignment : assignmentRepository
                .findByEnrollmentIdOrderBySequenceOrderAsc(enrollment.getId())) {
            if (!eventComplete(enrollment.getId(), assignment.getStudyEvent())) {
                StudyEvent event = assignment.getStudyEvent();
                throw new BadRequestException("No puedes completar la inscripcion: falta el evento '"
                        + event.getPhase().getName() + " / " + event.getWithinLevel().getName() + "'.");
            }
        }
    }

    private Group selectBalancedGroup(Experiment experiment, List<Enrollment> existing, MixedDesignConfig config) {
        List<Group> groups = groupRepository.findByExperimentId(experiment.getId());
        if (groups.isEmpty()) throw new BadRequestException("Mixed design has no groups");
        Map<Long, Long> counts = existing.stream().filter(e -> e.getGroup() != null)
                .collect(Collectors.groupingBy(e -> e.getGroup().getId(), Collectors.counting()));
        long minimum = groups.stream().mapToLong(g -> counts.getOrDefault(g.getId(), 0L)).min().orElse(0);
        List<Group> candidates = groups.stream().filter(g -> counts.getOrDefault(g.getId(), 0L) == minimum)
                .sorted(Comparator.comparing(Group::getId)).toList();
        int index = Math.floorMod(Long.hashCode(config.getSeed() + existing.size()), candidates.size());
        return candidates.get(index);
    }

    private boolean eventComplete(Long enrollmentId, StudyEvent event) {
        long required = questionRepository.countByPhaseId(event.getPhase().getId());
        long answered = responseRepository.findByEnrollmentIdAndStudyEventId(enrollmentId, event.getId()).size();
        return answered >= required;
    }
}
