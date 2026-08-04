package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import com.research.experimentplatform.service.CounterbalanceSequenceGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MixedSubjectsRulesTest {
    @Mock GroupRepository groupRepository;
    @Mock EnrollmentRepository enrollmentRepository;
    @Mock MixedDesignConfigRepository configRepository;
    @Mock StudyEventRepository eventRepository;
    @Mock EnrollmentStudyEventRepository assignmentRepository;
    @Mock QuestionRepository questionRepository;
    @Mock ResponseRepository responseRepository;

    private MixedSubjectsRules rules;

    @BeforeEach
    void setUp() {
        rules = new MixedSubjectsRules(groupRepository, enrollmentRepository, configRepository,
                eventRepository, assignmentRepository, questionRepository, responseRepository,
                new CounterbalanceSequenceGenerator());
    }

    @Test
    void onParticipantEnrolled_asignaBrazoYSecuenciaCompleta() {
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        experiment.setDesignType(DesignType.MIXED_SUBJECTS);
        Group a = new Group("A", null, null, experiment); a.setId(1L);
        Group b = new Group("B", null, null, experiment); b.setId(2L);
        DesignFactor within = new DesignFactor(); within.setId(5L); within.setLevels(new ArrayList<>());
        FactorLevel c1 = level(within, 10L, "A", 1);
        FactorLevel c2 = level(within, 20L, "B", 2);
        within.getLevels().addAll(List.of(c1, c2));
        MixedDesignConfig config = new MixedDesignConfig();
        config.setExperiment(experiment); config.setWithinFactor(within);
        config.setSequenceMethod(SequenceMethod.WILLIAMS); config.setSeed(123L);
        Phase phase = new Phase("Post", 1, experiment); phase.setId(30L);
        StudyEvent e1 = event(experiment, phase, c1, 100L);
        StudyEvent e2 = event(experiment, phase, c2, 200L);
        Enrollment enrollment = new Enrollment(new Participant(), experiment, EnrollmentStatus.ACTIVE);

        when(configRepository.findByExperimentId(1L)).thenReturn(Optional.of(config));
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of());
        when(groupRepository.findByExperimentId(1L)).thenReturn(List.of(a, b));
        when(eventRepository.findByExperimentIdOrderByEventOrderAscIdAsc(1L)).thenReturn(List.of(e1, e2));

        rules.onParticipantEnrolled(enrollment);

        assertNotNull(enrollment.getGroup());
        assertEquals(2, enrollment.getStudyEventAssignments().size());
        assertEquals(List.of(1, 2), enrollment.getStudyEventAssignments().stream()
                .map(EnrollmentStudyEvent::getSequenceOrder).toList());
        assertEquals(2, enrollment.getStudyEventAssignments().stream()
                .map(ae -> ae.getStudyEvent().getId()).distinct().count());
    }

    private FactorLevel level(DesignFactor factor, Long id, String code, int order) {
        FactorLevel level = new FactorLevel(); level.setId(id); level.setFactor(factor);
        level.setName(code); level.setCode(code); level.setLevelOrder(order); return level;
    }

    private StudyEvent event(Experiment experiment, Phase phase, FactorLevel level, Long id) {
        StudyEvent event = new StudyEvent(); event.setId(id); event.setExperiment(experiment);
        event.setPhase(phase); event.setWithinLevel(level); event.setEventOrder(level.getLevelOrder()); return event;
    }
}
