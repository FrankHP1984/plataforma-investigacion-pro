package com.research.experimentplatform.security;

import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import org.springframework.stereotype.Component;

@Component
public class OwnershipChecker {

    private final ExperimentRepository experimentRepository;
    private final EnrollmentRepository enrollmentRepository;

    public OwnershipChecker(ExperimentRepository experimentRepository, EnrollmentRepository enrollmentRepository) {
        this.experimentRepository = experimentRepository;
        this.enrollmentRepository = enrollmentRepository;
    }

    public boolean canModify(Experiment experiment, String supabaseId) {
        return experiment.getOwner().getSupabaseId().equals(supabaseId);
    }

    public void checkExperimentOwnership(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You don't have permission to modify this experiment");
        }
    }

    // Un participante no tiene owner directo: solo se relaciona con un investigador si está
    // inscrito (Enrollment) en al menos un experimento cuyo owner sea ese investigador.
    // Se comprueba antes de buscar el participante (403 antes que 404) para no revelar,
    // mediante el código de estado, si un ID de participante existe a quien no tiene relación.
    public void checkParticipantOwnership(Long participantId, String supabaseId) {
        boolean related = enrollmentRepository
                .existsByParticipantIdAndExperimentOwnerSupabaseId(participantId, supabaseId);
        if (!related) {
            throw new ForbiddenException("You don't have permission to view this participant");
        }
    }
}
