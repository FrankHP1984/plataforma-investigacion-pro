package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.repository.GroupRepository;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Random;

@Component
public class BetweenSubjectsRules implements DesignTypeRules {

    private final GroupRepository groupRepository;

    public BetweenSubjectsRules(GroupRepository groupRepository) {
        this.groupRepository = groupRepository;
    }

    @Override
    public DesignType type() {
        return DesignType.BETWEEN_SUBJECTS;
    }

    @Override
    public void validateStructureForActivation(Experiment experiment, List<Phase> phases, List<Group> groups) {
        if (groups.size() < 2) {
            throw new BadRequestException(ValidationMessages.cantidadGruposBetweenSubjects(groups.size()));
        }
        boolean allGroupsHavePhase = groups.stream().allMatch(g ->
                phases.stream().anyMatch(p -> p.getGroup() != null && p.getGroup().getId().equals(g.getId())));
        if (!allGroupsHavePhase) {
            throw new BadRequestException(ValidationMessages.BETWEEN_SUBJECTS_TODOS_LOS_GRUPOS_CON_FASE);
        }
    }

    @Override
    public boolean isTimeGated() {
        return true;
    }

    // La fase debe ser común (sin grupo) o pertenecer al grupo del participante.
    @Override
    public void validateGroupAccess(Phase phase, Enrollment enrollment) {
        if (phase.getGroup() == null) return;

        Long phaseGroupId = phase.getGroup().getId();
        Long participantGroupId = enrollment.getGroup() != null ? enrollment.getGroup().getId() : null;
        if (!phaseGroupId.equals(participantGroupId)) {
            throw new BadRequestException(ValidationMessages.FASE_NO_PERTENECE_AL_GRUPO);
        }
    }

    // Si no se asignó un grupo explícito al inscribirse, se asigna uno al azar.
    @Override
    public void onParticipantEnrolled(Enrollment enrollment) {
        if (enrollment.getGroup() != null) return;

        List<Group> grupos = groupRepository.findByExperimentId(enrollment.getExperiment().getId());
        if (!grupos.isEmpty()) {
            int indiceAleatorio = new Random().nextInt(grupos.size());
            enrollment.setGroup(grupos.get(indiceAleatorio));
        }
    }
}
