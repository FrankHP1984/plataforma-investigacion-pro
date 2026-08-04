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
    // La fecha de fin es opcional en general (el investigador puede dejar la fase abierta
    // y cerrarla manualmente), salvo en PRETEST_POSTTEST: al ser solo 2 fases sobre una única
    // línea temporal, una Pre sin fecha de fin se trata como abierta indefinidamente y genera
    // solapamiento/conflicto con la Post en cuanto esta se crea. Por eso ahí es obligatoria.
    public void validatePhaseDates(LocalDateTime startDate, LocalDateTime endDate) {
        dateRangeValidator.validateEndAfterStart(startDate, endDate);
    }

    public void validatePhaseEndDateRequired(LocalDateTime endDate, boolean requiresEndDate) {
        if (requiresEndDate && endDate == null) {
            throw new BadRequestException(ValidationMessages.PRETEST_POSTTEST_FECHA_FIN_OBLIGATORIA);
        }
    }

    // Trampa detectada en diseños de línea temporal única con más de 2 fases (p. ej.
    // LONGITUDINAL, que no exige fecha de fin como Pretest-Postest): una fase sin fecha de fin
    // se trata como abierta indefinidamente en validateNoOverlap, lo que bloquearía cualquier
    // fase posterior de la secuencia. Solo se permite dejarla abierta si es la última (mayor
    // phaseOrder); las fases intermedias deben tener fecha de fin.
    public void validateOpenEndedOnlyIfLast(Long experimentId, Integer phaseOrder, LocalDateTime endDate,
                                             Long excludePhaseId, boolean usesSingleTimeline) {
        if (!usesSingleTimeline || endDate != null || phaseOrder == null) return;

        List<Phase> existing = phaseRepository.findByExperimentId(experimentId);
        boolean existsLaterPhase = existing.stream()
                .filter(p -> excludePhaseId == null || !p.getId().equals(excludePhaseId))
                .anyMatch(p -> p.getPhaseOrder() != null && p.getPhaseOrder() > phaseOrder);
        if (existsLaterPhase) {
            throw new BadRequestException(ValidationMessages.FASE_ABIERTA_DEBE_SER_LA_ULTIMA);
        }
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
    public void validatePhaseOrderUnique(Long experimentId, Integer phaseOrder, Long excludePhaseId, Group newGroup) {
        Long newGroupId = newGroup != null ? newGroup.getId() : null;
        List<Phase> existing = phaseRepository.findByExperimentId(experimentId);
        for (Phase p : existing) {
            if (excludePhaseId != null && p.getId().equals(excludePhaseId)) continue;
            if (p.getPhaseOrder().equals(phaseOrder)) {
                Long existingGroupId = p.getGroup() != null ? p.getGroup().getId() : null;
                boolean distinctParallelGroups = newGroupId != null && existingGroupId != null
                        && !newGroupId.equals(existingGroupId);
                if (!distinctParallelGroups) {
                    throw new BadRequestException(ValidationMessages.ordenFaseDuplicado(phaseOrder));
                }
            }
        }
    }

    public void validatePhaseOrderUnique(Long experimentId, Integer phaseOrder, Long excludePhaseId) {
        validatePhaseOrderUnique(experimentId, phaseOrder, excludePhaseId, null);
    }

    // Comprueba que la nueva fase no se solape con las ya existentes.
    // - Una fase sin endDate se considera abierta indefinidamente desde su startDate (antes se
    //   ignoraba por completo, dejando sin detectar solapamientos entre olas/fases abiertas).
    // - Si ambas fases (la nueva y la existente) tienen un grupo asignado y son grupos distintos,
    //   se ignoran entre sí: en BETWEEN_SUBJECTS las fases de distintos grupos son pistas paralelas
    //   independientes que se ejecutan a propósito al mismo tiempo, no un solapamiento real.
    // excludePhaseId sirve para ignorar la propia fase al actualizar.
    // newPhaseOrder/usesSingleTimeline: en una línea temporal única el orden de las fases (ya
    // garantizado coherente por validateChronologicalOrder, y por validateOpenEndedOnlyIfLast
    // para la fase abierta) basta para saber cuál va antes; una fase sin fecha de fin que
    // precede a otra por orden no debe tratarse como si esa fase posterior nunca pudiera
    // empezar (y viceversa si la fase nueva es la abierta y va antes que una existente).
    public void validateNoOverlap(Long experimentId, LocalDateTime newStart, LocalDateTime newEnd,
                                   Long excludePhaseId, Group newGroup,
                                   Integer newPhaseOrder, boolean usesSingleTimeline) {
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

            if (usesSingleTimeline && newPhaseOrder != null && p.getPhaseOrder() != null
                    && !p.getPhaseOrder().equals(newPhaseOrder)) {
                boolean existingIsBeforeNew = p.getPhaseOrder() < newPhaseOrder;
                if (existingIsBeforeNew && p.getEndDate() == null) continue;
                if (!existingIsBeforeNew && newEnd == null) continue;
            }

            if (overlaps(newStart, newEnd, p.getStartDate(), p.getEndDate())) {
                throw new BadRequestException(ValidationMessages.fasesSolapadas(p.getName()));
            }
        }
    }

    // Punto débil identificado: el orden cronológico entre fases (relevante en diseños de
    // secuencia única, p. ej. LONGITUDINAL) solo se comprobaba al activar el experimento
    // (ExperimentValidator.validateChronologicalOrder), así que se podía crear o editar una
    // fase con un phaseOrder mayor pero fecha anterior a una fase con orden menor, y el
    // investigador no se enteraba hasta el intento de activación. Ahora se comprueba también
    // en creación/edición, cuando el diseño usa una única línea temporal (usesSingleTimeline).
    public void validateChronologicalOrder(Long experimentId, String phaseName, Integer phaseOrder,
                                            LocalDateTime startDate, Long excludePhaseId, Long groupId,
                                            boolean usesSingleTimeline) {
        if (!usesSingleTimeline || startDate == null || phaseOrder == null) return;

        List<Phase> existing = phaseRepository.findByExperimentId(experimentId);
        for (Phase p : existing) {
            if (excludePhaseId != null && p.getId().equals(excludePhaseId)) continue;
            if (p.getStartDate() == null || p.getPhaseOrder() == null) continue;

            Long existingGroupId = p.getGroup() != null ? p.getGroup().getId() : null;
            if (groupId != null && existingGroupId != null && !groupId.equals(existingGroupId)) continue;

            boolean rompeOrden = (p.getPhaseOrder() < phaseOrder && p.getStartDate().isAfter(startDate))
                    || (p.getPhaseOrder() > phaseOrder && p.getStartDate().isBefore(startDate));
            if (rompeOrden) {
                throw new BadRequestException(ValidationMessages.ordenCronologicoInconsistente(phaseName));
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
