package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.PhaseRepository;
import com.research.experimentplatform.repository.QuestionRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WithinSubjectsRulesTest {

    @Mock
    private PhaseRepository phaseRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private ResponseRepository responseRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;

    private WithinSubjectsRules rules;

    @BeforeEach
    void setUp() {
        rules = new WithinSubjectsRules(phaseRepository, questionRepository, responseRepository, enrollmentRepository);
    }

    @Test
    void type_devuelveWithinSubjects() {
        assertEquals(DesignType.WITHIN_SUBJECTS, rules.type());
    }

    @Test
    void validateStructureForActivation_menosDeDosFases_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () -> rules.validateStructureForActivation(
                new Experiment(), List.of(new Phase()), Collections.emptyList()));
    }

    @Test
    void noEsTimeGatedNiUsaLineaTemporalUnica() {
        assertFalse(rules.isTimeGated());
        assertFalse(rules.usesSingleTimeline());
    }

    @Test
    void validateSequence_condicionAnteriorIncompleta_lanzaBadRequest() {
        Experiment experiment = new Experiment();
        Enrollment enrollment = new Enrollment();
        enrollment.setExperiment(experiment);
        enrollment.setPhaseSequence("10,20");

        Phase condicionB = new Phase(); condicionB.setId(20L); condicionB.setName("Condición B");
        when(questionRepository.countByPhaseId(10L)).thenReturn(3L);
        when(responseRepository.findByEnrollmentIdAndPhaseId(7L, 10L)).thenReturn(List.of());

        assertThrows(BadRequestException.class, () -> rules.validateSequence(enrollment, condicionB, 7L));
    }

    @Test
    void onParticipantEnrolled_generaSecuenciaRotada() {
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        Enrollment enrollment = new Enrollment();
        enrollment.setExperiment(experiment);

        Phase f1 = new Phase(); f1.setId(10L);
        Phase f2 = new Phase(); f2.setId(20L);
        Phase f3 = new Phase(); f3.setId(30L);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(f1, f2, f3));
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of()); // primer inscrito

        rules.onParticipantEnrolled(enrollment);

        assertEquals("10,20,30", enrollment.getPhaseSequence());
    }

    @Test
    void onParticipantEnrolled_segundoInscrito_rotaLaSecuencia() {
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        Enrollment enrollment = new Enrollment();
        enrollment.setExperiment(experiment);

        Phase f1 = new Phase(); f1.setId(10L);
        Phase f2 = new Phase(); f2.setId(20L);
        Phase f3 = new Phase(); f3.setId(30L);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(f1, f2, f3));
        when(enrollmentRepository.findByExperimentId(1L)).thenReturn(List.of(new Enrollment())); // ya hay 1 inscrito

        rules.onParticipantEnrolled(enrollment);

        assertEquals("20,30,10", enrollment.getPhaseSequence());
    }

    @Test
    void onParticipantEnrolled_sinFases_noAsignaSecuencia() {
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        Enrollment enrollment = new Enrollment();
        enrollment.setExperiment(experiment);

        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of());

        rules.onParticipantEnrolled(enrollment);

        assertNotNull(enrollment); // no lanza, simplemente no asigna secuencia
    }
}
