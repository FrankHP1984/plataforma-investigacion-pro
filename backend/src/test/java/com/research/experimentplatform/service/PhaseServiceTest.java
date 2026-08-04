package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CreatePhaseRequest;
import com.research.experimentplatform.dto.UpdatePhaseRequest;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.GroupRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.DateRangeValidator;
import com.research.experimentplatform.validation.ExperimentValidator;
import com.research.experimentplatform.validation.PhaseValidator;
import com.research.experimentplatform.validation.designtype.DesignTypeRulesRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PhaseServiceTest {

    @Mock PhaseRepository phaseRepository;
    @Mock ExperimentRepository experimentRepository;
    @Mock GroupRepository groupRepository;
    @Mock QuestionRepository questionRepository;
    @Mock OwnershipChecker ownershipChecker;
    @Mock ExperimentValidator experimentValidator;
    @Mock DesignTypeRulesRegistry rulesRegistry;

    private PhaseService service;
    private Experiment experiment;

    @BeforeEach
    void setUp() {
        service = new PhaseService(phaseRepository, experimentRepository, groupRepository,
                questionRepository, ownershipChecker,
                new PhaseValidator(phaseRepository, new DateRangeValidator()),
                experimentValidator, rulesRegistry);
        experiment = new Experiment();
        experiment.setId(1L);
    }

    @Test
    void createPhase_rechazaDependenciaDeOtroBrazo() {
        Group control = new Group("Control", null, null, experiment);
        control.setId(1L);
        Group intervention = new Group("Intervencion", null, null, experiment);
        intervention.setId(2L);
        Phase prerequisite = new Phase("Post intervencion", 1, experiment);
        prerequisite.setId(10L);
        prerequisite.setGroup(intervention);
        CreatePhaseRequest request = new CreatePhaseRequest();
        request.setName("Seguimiento control");
        request.setPhaseOrder(2);
        request.setGroupId(1L);
        request.setPrerequisitePhaseIds(List.of(10L));

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "owner")).thenReturn(true);
        when(groupRepository.findById(1L)).thenReturn(Optional.of(control));
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(prerequisite));
        when(phaseRepository.findById(10L)).thenReturn(Optional.of(prerequisite));

        assertThrows(BadRequestException.class, () -> service.createPhase(1L, request, "owner"));
    }

    @Test
    void updatePhase_rechazaCicloEnDependencias() {
        Phase target = new Phase("Post", 3, experiment);
        target.setId(20L);
        Phase prerequisite = new Phase("Baseline", 2, experiment);
        prerequisite.setId(10L);
        prerequisite.setPrerequisites(new LinkedHashSet<>(List.of(target)));
        UpdatePhaseRequest request = new UpdatePhaseRequest();
        request.setName("Post");
        request.setPhaseOrder(3);
        request.setPrerequisitePhaseIds(List.of(10L));

        when(phaseRepository.findById(20L)).thenReturn(Optional.of(target));
        when(ownershipChecker.canModify(experiment, "owner")).thenReturn(true);
        when(phaseRepository.findByExperimentId(1L)).thenReturn(List.of(prerequisite, target));
        when(phaseRepository.findById(10L)).thenReturn(Optional.of(prerequisite));

        assertThrows(BadRequestException.class, () -> service.updatePhase(20L, request, "owner"));
    }
}
