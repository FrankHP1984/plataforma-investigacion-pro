package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ConfigureMixedDesignRequest;
import com.research.experimentplatform.dto.MixedDesignDTO;
import com.research.experimentplatform.dto.MixedFactorLevelRequest;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.ExperimentValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MixedDesignServiceTest {
    @Mock ExperimentRepository experimentRepository;
    @Mock GroupRepository groupRepository;
    @Mock PhaseRepository phaseRepository;
    @Mock DesignFactorRepository factorRepository;
    @Mock MixedDesignConfigRepository configRepository;
    @Mock StudyEventRepository eventRepository;
    @Mock EnrollmentStudyEventRepository assignmentRepository;
    @Mock OwnershipChecker ownershipChecker;
    @Mock ExperimentValidator experimentValidator;

    private MixedDesignService service;

    @BeforeEach
    void setUp() {
        service = new MixedDesignService(experimentRepository, groupRepository, phaseRepository,
                factorRepository, configRepository, eventRepository, assignmentRepository,
                ownershipChecker, experimentValidator);
    }

    @Test
    void configure_generaProductoFasePorCondicionYEnlazaGrupos() {
        Experiment experiment = new Experiment(); experiment.setId(1L);
        experiment.setDesignType(DesignType.MIXED_SUBJECTS); experiment.setStatus(ExperimentStatus.DRAFT);
        Group control = new Group("Control", null, null, experiment); control.setId(10L);
        Group treatment = new Group("Tratamiento", null, null, experiment); treatment.setId(20L);
        Phase baseline = new Phase("Baseline", 1, experiment); baseline.setId(100L);
        Phase post = new Phase("Post", 2, experiment); post.setId(200L);
        ConfigureMixedDesignRequest request = new ConfigureMixedDesignRequest("Brazo", "Condicion",
                List.of(new MixedFactorLevelRequest("Con ruido", "NOISE"),
                        new MixedFactorLevelRequest("Silencio", "SILENCE")),
                SequenceMethod.WILLIAMS, 77L);

        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "owner")).thenReturn(true);
        when(groupRepository.findByExperimentId(1L)).thenReturn(List.of(control, treatment));
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAscIdAsc(1L)).thenReturn(List.of(baseline, post));
        AtomicLong ids = new AtomicLong(1L);
        when(factorRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            DesignFactor factor = invocation.getArgument(0);
            factor.setId(ids.getAndIncrement());
            factor.getLevels().forEach(level -> level.setId(ids.getAndIncrement()));
            return factor;
        });
        when(configRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        MixedDesignDTO result = service.configure(1L, request, "owner");

        assertEquals(2, result.betweenFactor().levels().size());
        assertEquals(2, result.withinFactor().levels().size());
        assertEquals(4, result.events().size());
        assertEquals(control.getFactorLevel().getId(), result.betweenFactor().levels().get(0).id());
        ArgumentCaptor<List<StudyEvent>> events = ArgumentCaptor.forClass(List.class);
        verify(eventRepository).saveAll(events.capture());
        assertEquals(4, events.getValue().size());
    }
}
