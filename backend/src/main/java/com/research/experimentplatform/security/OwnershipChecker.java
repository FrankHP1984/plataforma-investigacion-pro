package com.research.experimentplatform.security;

import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.CollaboratorRole;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentCollaborator;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentCollaboratorRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;

// Unico punto de control de acceso a un experimento, usado desde todos los servicios.
//
// Fase B del plan de "equipos de investigadores y organizaciones": deja de preguntar solo "eres
// el owner?" para preguntar "que rol tienes en el equipo de este experimento?". Los tres roles
// (ver CollaboratorRole) se traducen aqui a tres niveles de permiso:
//
//   canView                    -> PI, colaborador y visor
//   canModify                  -> PI y colaborador (editar el diseno)
//   checkPrincipalInvestigator -> solo PI (acciones irreversibles y gestion del equipo)
//
// Nota de seguridad deliberada: el owner historico del experimento (Experiment.owner) sigue
// concediendo acceso aunque no exista su fila en experiment_collaborators. Es una salvaguarda
// de la transicion -- si el backfill de la migracion V10 fallara o una fila se borrara, el
// investigador que creo el experimento nunca se quedaria fuera de sus propios datos. Solo puede
// conceder permiso a quien ya lo tenia antes de la Fase B, nunca a un tercero.
@Component
public class OwnershipChecker {

    private final ExperimentRepository experimentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ExperimentCollaboratorRepository collaboratorRepository;

    public OwnershipChecker(ExperimentRepository experimentRepository,
                            EnrollmentRepository enrollmentRepository,
                            ExperimentCollaboratorRepository collaboratorRepository) {
        this.experimentRepository = experimentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.collaboratorRepository = collaboratorRepository;
    }

    // Permiso de escritura sobre el diseno del experimento: fases, preguntas, grupos, escalas.
    // Lo tienen el investigador principal y los colaboradores activos; el visor no.
    public boolean canModify(Experiment experiment, String supabaseId) {
        if (isLegacyOwner(experiment, supabaseId)) {
            return true;
        }
        return activeCollaborator(experiment, supabaseId)
                .map(ExperimentCollaborator::grantsWriteAccess)
                .orElse(false);
    }

    // Permiso de solo lectura: diseno, respuestas y estadisticas. Lo tienen los tres roles.
    public boolean canView(Experiment experiment, String supabaseId) {
        if (isLegacyOwner(experiment, supabaseId)) {
            return true;
        }
        return activeCollaborator(experiment, supabaseId).isPresent();
    }

    // Reservado a las acciones que el plan define como responsabilidad ultima del PI: activar o
    // finalizar el experimento, borrarlo, y gestionar el equipo y la afiliacion institucional.
    public boolean isPrincipalInvestigator(Experiment experiment, String supabaseId) {
        if (isLegacyOwner(experiment, supabaseId)) {
            return true;
        }
        return activeCollaborator(experiment, supabaseId)
                .map(ExperimentCollaborator::isPrincipalInvestigator)
                .orElse(false);
    }

    public void checkPrincipalInvestigator(Experiment experiment, String supabaseId) {
        if (!isPrincipalInvestigator(experiment, supabaseId)) {
            throw new ForbiddenException(
                    "Only the principal investigator can perform this action on the experiment");
        }
    }

    public void checkExperimentOwnership(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You don't have permission to modify this experiment");
        }
    }

    // Un participante no tiene owner directo: solo se relaciona con un investigador si está
    // inscrito (Enrollment) en al menos un experimento en cuyo equipo esté ese investigador.
    // Se comprueba antes de buscar el participante (403 antes que 404) para no revelar,
    // mediante el código de estado, si un ID de participante existe a quien no tiene relación.
    public void checkParticipantOwnership(Long participantId, String supabaseId) {
        boolean related = enrollmentRepository
                .existsByParticipantIdAndExperimentOwnerSupabaseId(participantId, supabaseId)
                || collaboratorRepository.existsActiveCollaboratorForParticipant(participantId, supabaseId);
        if (!related) {
            throw new ForbiddenException("You don't have permission to view this participant");
        }
    }

    // Salvaguarda de la transicion: quien figura como owner del experimento conserva el acceso
    // aunque su fila de colaborador no exista. Ver la nota de seguridad de la cabecera.
    private boolean isLegacyOwner(Experiment experiment, String supabaseId) {
        return experiment != null
                && experiment.getOwner() != null
                && experiment.getOwner().getSupabaseId() != null
                && experiment.getOwner().getSupabaseId().equals(supabaseId);
    }

    // Solo las pertenencias ACTIVE conceden permisos: una invitacion pendiente, rechazada o un
    // colaborador expulsado no dan ningun acceso.
    private Optional<ExperimentCollaborator> activeCollaborator(Experiment experiment, String supabaseId) {
        if (experiment == null || experiment.getId() == null || supabaseId == null) {
            return Optional.empty();
        }
        return collaboratorRepository
                .findByExperimentIdAndUserSupabaseId(experiment.getId(), supabaseId)
                .filter(ExperimentCollaborator::isActive);
    }

    // Expuesto para los servicios que necesitan saber el rol concreto, no solo si pueden o no.
    public Optional<CollaboratorRole> roleOf(Experiment experiment, String supabaseId) {
        return activeCollaborator(experiment, supabaseId).map(ExperimentCollaborator::getRole);
    }
}
