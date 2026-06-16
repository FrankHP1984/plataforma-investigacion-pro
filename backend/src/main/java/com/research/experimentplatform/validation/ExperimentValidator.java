package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.repository.GroupRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class ExperimentValidator {

    private static final Map<ExperimentStatus, Set<ExperimentStatus>> VALID_TRANSITIONS = Map.of(
            ExperimentStatus.DRAFT, Set.of(ExperimentStatus.ACTIVE),
            ExperimentStatus.ACTIVE, Set.of(ExperimentStatus.FINISHED),
            ExperimentStatus.FINISHED, Set.of()
    );

    private final PhaseRepository phaseRepository;
    private final GroupRepository groupRepository;
    private final DateRangeValidator dateRangeValidator;
    private final StatusTransitionValidator statusTransitionValidator;

    public ExperimentValidator(PhaseRepository phaseRepository, GroupRepository groupRepository,
                                DateRangeValidator dateRangeValidator,
                                StatusTransitionValidator statusTransitionValidator) {
        this.phaseRepository = phaseRepository;
        this.groupRepository = groupRepository;
        this.dateRangeValidator = dateRangeValidator;
        this.statusTransitionValidator = statusTransitionValidator;
    }

    public void validateExperimentDates(LocalDateTime startDate, LocalDateTime endDate) {
        dateRangeValidator.validateEndAfterStart(startDate, endDate);
        dateRangeValidator.validateEndNotInPast(endDate);
    }

    // Solo debe llamarse cuando se está fijando un startDate nuevo (creación, o edición mientras
    // está en DRAFT — una vez ACTIVE el startDate ya es inmutable y no se vuelve a comprobar).
    public void validateStartDateNotInPast(LocalDateTime startDate) {
        dateRangeValidator.validateStartNotInPast(startDate);
    }

    // Punto débil identificado: al reducir el rango de fechas de un experimento (típicamente el
    // endDate, que sigue editable en ACTIVE), nada comprobaba que las fases ya existentes siguieran
    // dentro del nuevo rango. Las fases están congeladas una vez ACTIVE, pero el rango del
    // experimento no lo estaba.
    public void validatePhasesWithinRange(Long experimentId, LocalDateTime newStart, LocalDateTime newEnd) {
        List<Phase> phases = phaseRepository.findByExperimentId(experimentId);
        for (Phase phase : phases) {
            if (newStart != null && phase.getStartDate() != null && phase.getStartDate().isBefore(newStart)) {
                throw new BadRequestException(ValidationMessages.faseQuedaFueraDelNuevoRango(phase.getName()));
            }
            if (newEnd != null && phase.getEndDate() != null && phase.getEndDate().isAfter(newEnd)) {
                throw new BadRequestException(ValidationMessages.faseQuedaFueraDelNuevoRango(phase.getName()));
            }
        }
    }

    public void validateStatusTransition(ExperimentStatus currentStatus, ExperimentStatus newStatus) {
        if (statusTransitionValidator.isAllowed(currentStatus, newStatus, VALID_TRANSITIONS)) {
            return;
        }
        if (currentStatus == ExperimentStatus.DRAFT) {
            throw new BadRequestException(ValidationMessages.EXPERIMENTO_DRAFT_SOLO_ACTIVAR);
        }
        if (currentStatus == ExperimentStatus.ACTIVE) {
            throw new BadRequestException(ValidationMessages.EXPERIMENTO_ACTIVE_SOLO_FINALIZAR);
        }
        throw new BadRequestException(ValidationMessages.EXPERIMENTO_FINALIZADO_INMUTABLE);
    }

    // La estructura (fases, grupos, tipo de diseño) solo es editable mientras el experimento
    // está en DRAFT. Una vez ACTIVE ya puede haber participantes inscritos y secuencias
    // (p.ej. contrabalanceo de WITHIN_SUBJECTS) calculadas sobre la estructura existente.
    public void validateStructureEditable(Experiment experiment) {
        if (experiment.getStatus() != ExperimentStatus.DRAFT) {
            throw new BadRequestException(ValidationMessages.ESTRUCTURA_SOLO_EDITABLE_EN_DRAFT);
        }
    }

    public void validateDesignTypeForActivation(Experiment experiment) {
        if (experiment.getDesignType() == null) return;

        List<Phase> phases = phaseRepository.findByExperimentId(experiment.getId());
        int count = phases.size();
        DesignType type = experiment.getDesignType();

        if (type == DesignType.CROSS_SECTIONAL) {
            if (count != 1) {
                throw new BadRequestException(ValidationMessages.cantidadFasesTransversal(count));
            }
        } else if (type == DesignType.PRETEST_POSTTEST) {
            if (count != 2) {
                throw new BadRequestException(ValidationMessages.cantidadFasesPretestPosttest(count));
            }
        } else if (type == DesignType.LONGITUDINAL) {
            if (count < 2) {
                throw new BadRequestException(ValidationMessages.cantidadFasesLongitudinal(count));
            }
            boolean allHaveDates = phases.stream().allMatch(p -> p.getStartDate() != null);
            if (!allHaveDates) {
                throw new BadRequestException(ValidationMessages.LONGITUDINAL_TODAS_LAS_FASES_CON_FECHA);
            }
        } else if (type == DesignType.WITHIN_SUBJECTS) {
            if (count < 2) {
                throw new BadRequestException(ValidationMessages.cantidadFasesWithinSubjects(count));
            }
        } else if (type == DesignType.BETWEEN_SUBJECTS) {
            List<Group> groups = groupRepository.findByExperimentId(experiment.getId());
            if (groups.size() < 2) {
                throw new BadRequestException(ValidationMessages.cantidadGruposBetweenSubjects(groups.size()));
            }
            boolean allGroupsHavePhase = groups.stream().allMatch(g ->
                    phases.stream().anyMatch(p -> p.getGroup() != null && p.getGroup().getId().equals(g.getId())));
            if (!allGroupsHavePhase) {
                throw new BadRequestException(ValidationMessages.BETWEEN_SUBJECTS_TODOS_LOS_GRUPOS_CON_FASE);
            }
        }

        validatePhasesHaveQuestions(phases);
        // El orden cronológico solo tiene sentido en diseños de secuencia única (una sola línea
        // temporal). En WITHIN_SUBJECTS el orden real lo da el contrabalanceo por participante, no
        // el calendario; en BETWEEN_SUBJECTS las fases de distintos grupos son pistas paralelas.
        if (type == DesignType.LONGITUDINAL || type == DesignType.PRETEST_POSTTEST) {
            validateChronologicalOrder(phases);
        }
    }

    // Punto débil identificado: hoy se podía activar un experimento con fases vacías
    // que no producirían ningún dato. Aplica a los 5 DesignType por igual.
    private void validatePhasesHaveQuestions(List<Phase> phases) {
        for (Phase phase : phases) {
            if (phase.getQuestions() == null || phase.getQuestions().isEmpty()) {
                throw new BadRequestException(ValidationMessages.faseSinPreguntas(phase.getName()));
            }
        }
    }

    // Punto débil identificado: nada impedía que una fase con phaseOrder mayor tuviera
    // una fecha de inicio anterior a una fase con phaseOrder menor, rompiendo la secuencia.
    private void validateChronologicalOrder(List<Phase> phases) {
        List<Phase> sortedByOrder = phases.stream()
                .sorted(Comparator.comparing(Phase::getPhaseOrder))
                .toList();

        for (int i = 1; i < sortedByOrder.size(); i++) {
            Phase previous = sortedByOrder.get(i - 1);
            Phase current = sortedByOrder.get(i);

            Long previousGroupId = previous.getGroup() != null ? previous.getGroup().getId() : null;
            Long currentGroupId = current.getGroup() != null ? current.getGroup().getId() : null;
            if (previousGroupId != null && currentGroupId != null && !previousGroupId.equals(currentGroupId)) {
                continue;
            }

            if (previous.getStartDate() != null && current.getStartDate() != null
                    && current.getStartDate().isBefore(previous.getStartDate())) {
                throw new BadRequestException(ValidationMessages.ordenCronologicoInconsistente(current.getName()));
            }
        }
    }
}
