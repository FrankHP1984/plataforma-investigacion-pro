package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.repository.PhaseRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
public class PhaseValidator {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PhaseRepository phaseRepository;
    private final DateRangeValidator dateRangeValidator;

    public PhaseValidator(PhaseRepository phaseRepository, DateRangeValidator dateRangeValidator) {
        this.phaseRepository = phaseRepository;
        this.dateRangeValidator = dateRangeValidator;
    }

    // Para LONGITUDINAL y PRETEST_POSTTEST la fecha de inicio es obligatoria.
    // La fecha de fin es siempre opcional: el investigador puede dejar la fase abierta
    // y cerrarla manualmente cuando finalice el experimento.
    public void validatePhaseDates(LocalDateTime startDate, LocalDateTime endDate) {
        dateRangeValidator.validateEndAfterStart(startDate, endDate);
    }

    // Las fechas de la fase deben estar dentro del rango del experimento (si este tiene fechas definidas).
    public void validatePhaseWithinExperimentRange(Experiment experiment, LocalDateTime startDate, LocalDateTime endDate) {
        if (experiment.getStartDate() != null && startDate != null
                && startDate.isBefore(experiment.getStartDate())) {
            throw new BadRequestException(
                    ValidationMessages.faseFueraDeRangoInicio(experiment.getStartDate().format(FORMATTER)));
        }
        if (experiment.getEndDate() != null && endDate != null
                && endDate.isAfter(experiment.getEndDate())) {
            throw new BadRequestException(
                    ValidationMessages.faseFueraDeRangoFin(experiment.getEndDate().format(FORMATTER)));
        }
    }

    // Cada fase dentro de un experimento debe tener un orden único para evitar ambigüedad.
    public void validatePhaseOrderUnique(Long experimentId, Integer phaseOrder, Long excludePhaseId) {
        List<Phase> existing = phaseRepository.findByExperimentId(experimentId);
        for (Phase p : existing) {
            if (excludePhaseId != null && p.getId().equals(excludePhaseId)) continue;
            if (p.getPhaseOrder().equals(phaseOrder)) {
                throw new BadRequestException(ValidationMessages.ordenFaseDuplicado(phaseOrder));
            }
        }
    }

    // Comprueba que la nueva fase no se solape con las ya existentes.
    // - Una fase sin endDate se considera abierta indefinidamente desde su startDate (antes se
    //   ignoraba por completo, dejando sin detectar solapamientos entre olas/fases abiertas).
    // - Si ambas fases (la nueva y la existente) tienen un grupo asignado y son grupos distintos,
    //   se ignoran entre sí: en BETWEEN_SUBJECTS las fases de distintos grupos son pistas paralelas
    //   independientes que se ejecutan a propósito al mismo tiempo, no un solapamiento real.
    // excludePhaseId sirve para ignorar la propia fase al actualizar.
    public void validateNoOverlap(Long experimentId, LocalDateTime newStart, LocalDateTime newEnd,
                                   Long excludePhaseId, Group newGroup) {
        if (newStart == null) return;

        Long newGroupId = newGroup != null ? newGroup.getId() : null;
        List<Phase> existing = phaseRepository.findByExperimentId(experimentId);
        for (Phase p : existing) {
            if (excludePhaseId != null && p.getId().equals(excludePhaseId)) continue;
            if (p.getStartDate() == null) continue;

            Long existingGroupId = p.getGroup() != null ? p.getGroup().getId() : null;
            if (newGroupId != null && existingGroupId != null && !newGroupId.equals(existingGroupId)) {
                continue;
            }

            if (overlaps(newStart, newEnd, p.getStartDate(), p.getEndDate())) {
                throw new BadRequestException(ValidationMessages.fasesSolapadas(p.getName()));
            }
        }
    }

    private boolean overlaps(LocalDateTime newStart, LocalDateTime newEnd,
                              LocalDateTime existingStart, LocalDateTime existingEnd) {
        if (newEnd != null && existingEnd != null) {
            return newStart.isBefore(existingEnd) && newEnd.isAfter(existingStart);
        }
        if (newEnd != null) {
            // La fase existente es abierta: hay solapamiento si la nueva llega hasta su inicio o más allá.
            return newEnd.isAfter(existingStart);
        }
        if (existingEnd != null) {
            // La nueva fase es abierta: hay solapamiento si empieza antes de que termine la existente.
            return newStart.isBefore(existingEnd);
        }
        // Ambas son abiertas indefinidamente: se solapan desde el más tardío de los dos inicios.
        return true;
    }
}
