package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.model.StudyEvent;

import java.util.List;

/**
 * Encapsula todo el comportamiento específico de un {@link DesignType}. Cada implementación cubre
 * solo lo que le aplica a su diseño (el resto queda en el no-op por defecto), evitando que añadir un
 * diseño nuevo obligue a tocar if/else repartidos por varias clases (ExperimentValidator,
 * ResponseValidator, EnrollmentService).
 */
public interface DesignTypeRules {

    DesignType type();

    /** Recuento de fases/grupos exigido para poder activar el experimento. */
    void validateStructureForActivation(Experiment experiment, List<Phase> phases, List<Group> groups);

    /** Si las fases de este diseño controlan el acceso por ventana de fechas. */
    default boolean isTimeGated() {
        return false;
    }

    /** Si las fases de este diseño exigen fecha de fin obligatoria (evita fases abiertas que se solapen). */
    default boolean requiresPhaseEndDate() {
        return false;
    }

    /** Si el orden de las fases (phaseOrder) representa una única línea temporal real. */
    default boolean usesSingleTimeline() {
        return false;
    }

    /** Restricción de acceso a una fase según el grupo del participante (solo BETWEEN_SUBJECTS). */
    default void validateGroupAccess(Phase phase, Enrollment enrollment) {
    }

    /** Bloqueo secuencial: no acceder a una fase sin completar la anterior (PRETEST_POSTTEST, WITHIN_SUBJECTS). */
    default void validateSequence(Enrollment enrollment, Phase phase, Long enrollmentId) {
    }

    /** Efectos al inscribir un participante (auto-asignación de grupo, generación de secuencia). */
    default void onParticipantEnrolled(Enrollment enrollment) {
    }

    /** Acceso y precedencia de un evento factorial concreto (solo MIXED_SUBJECTS). */
    default void validateStudyEvent(Enrollment enrollment, StudyEvent event, Long enrollmentId) {
    }

    /** Validaciones adicionales antes de completar una inscripcion. */
    default void validateCompletion(Enrollment enrollment) {
    }

    // Por defecto, las fases relevantes para completar la inscripción son las comunes (sin grupo)
    // más las del grupo propio del participante (si tiene uno asignado). Esto ya cubre
    // correctamente PRETEST_POSTTEST, WITHIN_SUBJECTS, LONGITUDINAL y CROSS_SECTIONAL (todas sus
    // fases están sin grupo) y BETWEEN_SUBJECTS (mezcla de fases comunes y por grupo) sin
    // necesidad de sobrescribir este método en cada implementación.
    /** Fases cuyas preguntas debe haber respondido esta inscripción para poder marcarse como completada. */
    default List<Long> relevantPhaseIdsForCompletion(Enrollment enrollment, List<Phase> allPhases) {
        Long enrollmentGroupId = enrollment.getGroup() != null ? enrollment.getGroup().getId() : null;
        return allPhases.stream()
                .filter(p -> p.getGroup() == null
                        || (enrollmentGroupId != null && p.getGroup().getId().equals(enrollmentGroupId)))
                .map(Phase::getId)
                .toList();
    }
}
