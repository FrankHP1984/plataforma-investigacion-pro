package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Phase;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PretestPosttestRulesTest {

    @Mock
    private PhaseRepository phaseRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private ResponseRepository responseRepository;

    private PretestPosttestRules rules;

    @BeforeEach
    void setUp() {
        rules = new PretestPosttestRules(phaseRepository, questionRepository, responseRepository);
    }

    @Test
    void type_devuelvePretestPosttest() {
        assertEquals(DesignType.PRETEST_POSTTEST, rules.type());
    }

    @Test
    void validateStructureForActivation_dosFases_noLanza() {
        assertDoesNotThrow(() -> rules.validateStructureForActivation(
                new Experiment(), List.of(new Phase(), new Phase()), Collections.emptyList()));
    }

    @Test
    void validateStructureForActivation_unaFase_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () -> rules.validateStructureForActivation(
                new Experiment(), List.of(new Phase()), Collections.emptyList()));
    }

    @Test
    void usesSingleTimeline_true_yNoEsTimeGated() {
        assertTrue(rules.usesSingleTimeline());
        assertFalse(rules.isTimeGated());
    }

    @Test
    void validateSequence_posttestSinPretestCompleto_lanzaBadRequest() {
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        Enrollment enrollment = new Enrollment();
        enrollment.setExperiment(experiment);

        Phase pretest = new Phase(); pretest.setId(1L); pretest.setName("Pretest"); pretest.setPhaseOrder(1);
        Phase posttest = new Phase(); posttest.setId(2L); posttest.setPhaseOrder(2);
        when(phaseRepository.findByExperimentIdOrderByPhaseOrderAsc(1L)).thenReturn(List.of(pretest, posttest));
        when(questionRepository.countByPhaseId(1L)).thenReturn(2L);
        when(responseRepository.findByEnrollmentIdAndPhaseId(50L, 1L)).thenReturn(List.of());

        assertThrows(BadRequestException.class, () -> rules.validateSequence(enrollment, posttest, 50L));
    }
}
