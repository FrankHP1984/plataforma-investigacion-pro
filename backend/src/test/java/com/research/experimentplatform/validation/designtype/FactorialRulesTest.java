package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FactorialRulesTest {
    @Test void activationAndBalancingSupportTwoByThree() {
        FactorialDesignConfigRepository configs = mock(FactorialDesignConfigRepository.class);
        FactorialCellRepository cellRepository = mock(FactorialCellRepository.class);
        DesignFactorRepository factorRepository = mock(DesignFactorRepository.class);
        EnrollmentRepository enrollments = mock(EnrollmentRepository.class);
        FactorialRules rules = new FactorialRules(configs, cellRepository, factorRepository, enrollments);
        Experiment experiment = new Experiment(); experiment.setId(1L); experiment.setDesignType(DesignType.FACTORIAL);
        FactorialDesignConfig config = new FactorialDesignConfig(); config.setExperiment(experiment); config.setSeed(7L);
        List<DesignFactor> factors = List.of(factor("A", 1, 2), factor("B", 2, 3));
        List<FactorialCell> cells = matrix(config, experiment, factors);
        when(configs.findByExperimentId(1L)).thenReturn(Optional.of(config));
        when(configs.findByExperimentIdForUpdate(1L)).thenReturn(Optional.of(config));
        when(factorRepository.findByExperimentIdOrderByFactorOrderAsc(1L)).thenReturn(factors);
        when(cellRepository.findByConfigExperimentIdOrderByCellOrderAsc(1L)).thenReturn(cells);
        Phase common = new Phase(); common.setId(9L);
        assertDoesNotThrow(() -> rules.validateStructureForActivation(experiment, List.of(common), cells.stream().map(FactorialCell::getGroup).toList()));

        Enrollment previous = new Enrollment(); previous.setGroup(cells.get(0).getGroup());
        when(enrollments.findByExperimentId(1L)).thenReturn(List.of(previous));
        Enrollment incoming = new Enrollment(); incoming.setExperiment(experiment); rules.onParticipantEnrolled(incoming);
        assertNotNull(incoming.getGroup()); assertNotEquals(cells.get(0).getGroup().getId(), incoming.getGroup().getId());
    }

    private static DesignFactor factor(String name, int order, int levels) {
        DesignFactor factor = new DesignFactor(); factor.setId((long) order); factor.setName(name); factor.setFactorOrder(order);
        for (int i = 0; i < levels; i++) { FactorLevel level = new FactorLevel(); level.setId((long) order * 10 + i); level.setFactor(factor); level.setName(name + i); level.setCode(name + i); factor.getLevels().add(level); }
        return factor;
    }
    private static List<FactorialCell> matrix(FactorialDesignConfig config, Experiment experiment, List<DesignFactor> factors) {
        List<List<FactorLevel>> combinations = new ArrayList<>(); combine(factors, 0, new ArrayList<>(), combinations); List<FactorialCell> result = new ArrayList<>();
        for (int i = 0; i < combinations.size(); i++) { Group group = new Group("cell" + i, "", null, experiment); group.setId((long) i + 1); FactorialCell cell = new FactorialCell(); cell.setConfig(config); cell.setGroup(group); cell.setCellOrder(i + 1);
            for (int f = 0; f < factors.size(); f++) { FactorialCellLevel link = new FactorialCellLevel(); link.setCell(cell); link.setFactorLevel(combinations.get(i).get(f)); link.setFactorOrder(f + 1); cell.getLevels().add(link); } result.add(cell); }
        return result;
    }
    private static void combine(List<DesignFactor> factors, int index, List<FactorLevel> current, List<List<FactorLevel>> result) { if (index == factors.size()) { result.add(List.copyOf(current)); return; } for (FactorLevel level : factors.get(index).getLevels()) { current.add(level); combine(factors, index + 1, current, result); current.remove(current.size() - 1); } }
}
