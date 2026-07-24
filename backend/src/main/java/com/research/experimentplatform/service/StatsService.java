package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ExperimentStatsDTO;
import com.research.experimentplatform.dto.GroupStatsDTO;
import com.research.experimentplatform.dto.PhaseStatsDTO;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.model.Response;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.GroupRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class StatsService {

    private final ExperimentRepository experimentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final GroupRepository groupRepository;
    private final PhaseRepository phaseRepository;
    private final QuestionRepository questionRepository;
    private final ResponseRepository responseRepository;
    private final OwnershipChecker ownershipChecker;

    public StatsService(ExperimentRepository experimentRepository,
                         EnrollmentRepository enrollmentRepository,
                         GroupRepository groupRepository,
                         PhaseRepository phaseRepository,
                         QuestionRepository questionRepository,
                         ResponseRepository responseRepository,
                         OwnershipChecker ownershipChecker) {
        this.experimentRepository = experimentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.groupRepository = groupRepository;
        this.phaseRepository = phaseRepository;
        this.questionRepository = questionRepository;
        this.responseRepository = responseRepository;
        this.ownershipChecker = ownershipChecker;
    }

    public ExperimentStatsDTO getExperimentStats(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view stats for this experiment");
        }

        List<Enrollment> enrollments = enrollmentRepository.findByExperimentId(experimentId);
        long total = enrollments.size();
        long active = enrollments.stream().filter(e -> e.getStatus() == EnrollmentStatus.ACTIVE).count();
        long completed = enrollments.stream().filter(e -> e.getStatus() == EnrollmentStatus.COMPLETED).count();
        double completionRate = percentage(completed, total);

        List<GroupStatsDTO> byGroup = groupRepository.findByExperimentId(experimentId).stream()
                .map(group -> groupStats(group, enrollments))
                .toList();

        List<Response> allResponses = responseRepository.findByExperimentId(experimentId);
        List<PhaseStatsDTO> byPhase = phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(experimentId).stream()
                .map(phase -> phaseStats(phase, allResponses, total))
                .toList();

        return new ExperimentStatsDTO(total, active, completed, completionRate, byGroup, byPhase);
    }

    private GroupStatsDTO groupStats(Group group, List<Enrollment> enrollments) {
        List<Enrollment> inGroup = enrollments.stream()
                .filter(e -> e.getGroup() != null && e.getGroup().getId().equals(group.getId()))
                .toList();
        long enrolled = inGroup.size();
        long completed = inGroup.stream().filter(e -> e.getStatus() == EnrollmentStatus.COMPLETED).count();
        return new GroupStatsDTO(group.getId(), group.getName(), enrolled, completed, percentage(completed, enrolled));
    }

    private PhaseStatsDTO phaseStats(Phase phase, List<Response> allResponses, long totalEnrollments) {
        long questionCount = questionRepository.countByPhaseId(phase.getId());

        List<Response> phaseResponses = allResponses.stream()
                .filter(r -> r.getQuestion().getPhase().getId().equals(phase.getId()))
                .toList();
        long responsesReceived = phaseResponses.size();
        long possibleResponses = questionCount * totalEnrollments;
        double responseRate = percentage(responsesReceived, possibleResponses);

        Double avgCompletionSeconds = averageCompletionSeconds(phaseResponses);

        return new PhaseStatsDTO(phase.getId(), phase.getName(), (int) questionCount,
                responsesReceived, responseRate, avgCompletionSeconds);
    }

    // Duración por inscripción = última respuesta - primera respuesta de esa fase. Se promedia
    // solo entre inscripciones con al menos 2 respuestas (con 1 sola no hay intervalo que medir).
    private Double averageCompletionSeconds(List<Response> phaseResponses) {
        Map<Long, List<Response>> byEnrollment = phaseResponses.stream()
                .collect(Collectors.groupingBy(r -> r.getEnrollment().getId()));

        List<Long> durations = byEnrollment.values().stream()
                .filter(responses -> responses.size() >= 2)
                .map(responses -> {
                    LocalDateTime min = responses.stream().map(Response::getSubmittedAt)
                            .min(Comparator.naturalOrder()).orElseThrow();
                    LocalDateTime max = responses.stream().map(Response::getSubmittedAt)
                            .max(Comparator.naturalOrder()).orElseThrow();
                    return Duration.between(min, max).getSeconds();
                })
                .toList();

        if (durations.isEmpty()) {
            return null;
        }
        return durations.stream().mapToLong(Long::longValue).average().orElse(0);
    }

    private double percentage(long part, long total) {
        if (total == 0) {
            return 0.0;
        }
        return Math.round(part * 10000.0 / total) / 100.0;
    }
}
