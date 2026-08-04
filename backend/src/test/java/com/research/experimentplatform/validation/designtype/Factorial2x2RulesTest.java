package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.FactorialCellRepository;
import com.research.experimentplatform.repository.FactorialDesignConfigRepository;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class Factorial2x2RulesTest {
    @Test
    void enrollmentUsesOneOfLeastRepresentedCells() {
        FactorialDesignConfigRepository configs = mock(FactorialDesignConfigRepository.class);
        FactorialCellRepository cellsRepo = mock(FactorialCellRepository.class);
        EnrollmentRepository enrollments = mock(EnrollmentRepository.class);
        Factorial2x2Rules rules = new Factorial2x2Rules(configs, cellsRepo, enrollments);
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        experiment.setDesignType(DesignType.FACTORIAL_2X2);
        FactorialDesignConfig config = new FactorialDesignConfig();
        config.setExperiment(experiment);
        config.setSeed(7L);
        List<FactorialCell> cells = fourCells(config, experiment);
        when(configs.findByExperimentIdForUpdate(1L)).thenReturn(Optional.of(config));
        when(cellsRepo.findByConfigExperimentIdOrderByCellOrderAsc(1L)).thenReturn(cells);
        Enrollment previous = new Enrollment();
        previous.setGroup(cells.get(0).getGroup());
        when(enrollments.findByExperimentId(1L)).thenReturn(List.of(previous));
        Enrollment incoming = new Enrollment();
        incoming.setExperiment(experiment);

        rules.onParticipantEnrolled(incoming);

        assertNotNull(incoming.getGroup());
        assertNotEquals(cells.get(0).getGroup().getId(), incoming.getGroup().getId());
    }

    @Test
    void activationAcceptsFourCellsAndCommonPhase() {
        FactorialDesignConfigRepository configs = mock(FactorialDesignConfigRepository.class);
        FactorialCellRepository cellsRepo = mock(FactorialCellRepository.class);
        EnrollmentRepository enrollments = mock(EnrollmentRepository.class);
        Factorial2x2Rules rules = new Factorial2x2Rules(configs, cellsRepo, enrollments);
        Experiment experiment = new Experiment(); experiment.setId(1L);
        FactorialDesignConfig config = configured(experiment);
        List<FactorialCell> cells = fourCells(config, experiment);
        when(configs.findByExperimentId(1L)).thenReturn(Optional.of(config));
        when(cellsRepo.findByConfigExperimentIdOrderByCellOrderAsc(1L)).thenReturn(cells);
        Phase common = new Phase(); common.setId(9L);

        assertDoesNotThrow(() -> rules.validateStructureForActivation(experiment, List.of(common),
                cells.stream().map(FactorialCell::getGroup).toList()));
    }

    private static FactorialDesignConfig configured(Experiment experiment) {
        FactorialDesignConfig config = new FactorialDesignConfig();
        config.setExperiment(experiment);
        config.setSeed(7L);
        DesignFactor a = new DesignFactor(); a.setName("A");
        DesignFactor b = new DesignFactor(); b.setName("B");
        for (int i = 0; i < 2; i++) {
            FactorLevel al = new FactorLevel(); al.setId((long) i + 1); al.setCode("A" + i); al.setName("A" + i); a.getLevels().add(al);
            FactorLevel bl = new FactorLevel(); bl.setId((long) i + 3); bl.setCode("B" + i); bl.setName("B" + i); b.getLevels().add(bl);
        }
        config.setFactorA(a); config.setFactorB(b);
        return config;
    }

    private static List<FactorialCell> fourCells(FactorialDesignConfig config, Experiment experiment) {
        if (config.getFactorA() == null) config = configured(experiment);
        List<FactorialCell> result = new ArrayList<>();
        int order = 1;
        for (FactorLevel a : config.getFactorA().getLevels()) for (FactorLevel b : config.getFactorB().getLevels()) {
            Group group = new Group(a.getName() + b.getName(), "", null, experiment); group.setId((long) order);
            FactorialCell cell = new FactorialCell(); cell.setConfig(config); cell.setGroup(group);
            cell.setFactorALevel(a); cell.setFactorBLevel(b); cell.setCellOrder(order++); result.add(cell);
        }
        return result;
    }
}
