package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.repository.GroupRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BetweenSubjectsRulesTest {

    @Mock
    private GroupRepository groupRepository;

    private BetweenSubjectsRules rules;

    @BeforeEach
    void setUp() {
        rules = new BetweenSubjectsRules(groupRepository);
    }

    @Test
    void type_devuelveBetweenSubjects() {
        assertEquals(DesignType.BETWEEN_SUBJECTS, rules.type());
    }

    @Test
    void validateStructureForActivation_unSoloGrupo_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () -> rules.validateStructureForActivation(
                new Experiment(), Collections.emptyList(), List.of(new Group())));
    }

    @Test
    void validateStructureForActivation_grupoSinFaseAsignada_lanzaBadRequest() {
        Group grupoA = new Group(); grupoA.setId(1L);
        Group grupoB = new Group(); grupoB.setId(2L);
        Phase faseDeA = new Phase(); faseDeA.setGroup(grupoA);

        assertThrows(BadRequestException.class, () -> rules.validateStructureForActivation(
                new Experiment(), List.of(faseDeA), List.of(grupoA, grupoB)));
    }

    @Test
    void validateStructureForActivation_todosLosGruposConFase_noLanza() {
        Group grupoA = new Group(); grupoA.setId(1L);
        Group grupoB = new Group(); grupoB.setId(2L);
        Phase faseDeA = new Phase(); faseDeA.setGroup(grupoA);
        Phase faseDeB = new Phase(); faseDeB.setGroup(grupoB);

        assertDoesNotThrow(() -> rules.validateStructureForActivation(
                new Experiment(), List.of(faseDeA, faseDeB), List.of(grupoA, grupoB)));
    }

    @Test
    void validateStructureForActivation_admiteBasalPostYSeguimientoEnBrazosParalelos() {
        Group control = new Group(); control.setId(1L);
        Group intervention = new Group(); intervention.setId(2L);

        Phase baseline = phase(10L, null);
        Phase postControl = phase(11L, control);
        Phase postIntervention = phase(12L, intervention);
        Phase followUpControl = phase(13L, control);
        Phase followUpIntervention = phase(14L, intervention);

        assertDoesNotThrow(() -> rules.validateStructureForActivation(
                new Experiment(),
                List.of(baseline, postControl, postIntervention, followUpControl, followUpIntervention),
                List.of(control, intervention)));
    }

    @Test
    void relevantPhaseIdsForCompletion_incluyeComunesYTodosLosMomentosDelBrazoPropio() {
        Group control = new Group(); control.setId(1L);
        Group intervention = new Group(); intervention.setId(2L);
        Enrollment enrollment = new Enrollment();
        enrollment.setGroup(control);

        List<Phase> phases = List.of(
                phase(10L, null),
                phase(11L, control),
                phase(12L, intervention),
                phase(13L, control),
                phase(14L, intervention));

        assertEquals(List.of(10L, 11L, 13L),
                rules.relevantPhaseIdsForCompletion(enrollment, phases));
    }

    @Test
    void esTimeGated() {
        assertTrue(rules.isTimeGated());
    }

    @Test
    void validateGroupAccess_grupoDistinto_lanzaBadRequest() {
        Group grupoFase = new Group(); grupoFase.setId(1L);
        Group grupoParticipante = new Group(); grupoParticipante.setId(2L);
        Phase phase = new Phase(); phase.setGroup(grupoFase);
        Enrollment enrollment = new Enrollment(); enrollment.setGroup(grupoParticipante);

        assertThrows(BadRequestException.class, () -> rules.validateGroupAccess(phase, enrollment));
    }

    @Test
    void onParticipantEnrolled_sinGrupoExplicito_asignaUnoAlAzar() {
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        Enrollment enrollment = new Enrollment();
        enrollment.setExperiment(experiment);

        Group grupo = new Group(); grupo.setId(5L);
        when(groupRepository.findByExperimentId(1L)).thenReturn(List.of(grupo));

        rules.onParticipantEnrolled(enrollment);

        assertNotNull(enrollment.getGroup());
        assertEquals(5L, enrollment.getGroup().getId());
    }

    @Test
    void onParticipantEnrolled_yaTieneGrupoExplicito_noLoSobreescribe() {
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        Enrollment enrollment = new Enrollment();
        enrollment.setExperiment(experiment);
        Group grupoExplicito = new Group(); grupoExplicito.setId(99L);
        enrollment.setGroup(grupoExplicito);

        rules.onParticipantEnrolled(enrollment);

        assertEquals(99L, enrollment.getGroup().getId());
    }

    private static Phase phase(Long id, Group group) {
        Phase phase = new Phase();
        phase.setId(id);
        phase.setGroup(group);
        return phase;
    }
}
