package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ConfigureFactorial2x2Request;
import com.research.experimentplatform.dto.FactorialDesignDTO;
import com.research.experimentplatform.dto.FactorialAnalysisDTO;
import com.research.experimentplatform.dto.MixedFactorLevelRequest;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.ExperimentValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FactorialDesignServiceTest {
    @Mock ExperimentRepository experimentRepository;
    @Mock GroupRepository groupRepository;
    @Mock DesignFactorRepository factorRepository;
    @Mock FactorialDesignConfigRepository configRepository;
    @Mock FactorialCellRepository cellRepository;
    @Mock ResponseRepository responseRepository;
    @Mock OwnershipChecker ownershipChecker;
    @Mock ExperimentValidator experimentValidator;
    FactorialDesignService service;

    @BeforeEach
    void setUp() {
        service = new FactorialDesignService(experimentRepository, groupRepository, factorRepository,
                configRepository, cellRepository, responseRepository, ownershipChecker, experimentValidator);
    }

    @Test
    void configure_createsCartesianFourCells() {
        User owner = new User("owner", "owner@test.dev", UserRole.RESEARCHER);
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        experiment.setOwner(owner);
        experiment.setStatus(ExperimentStatus.DRAFT);
        experiment.setDesignType(DesignType.FACTORIAL_2X2);
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "owner")).thenReturn(true);
        when(configRepository.findByExperimentId(1L)).thenReturn(Optional.empty());
        when(groupRepository.findByExperimentId(1L)).thenReturn(List.of());
        AtomicLong ids = new AtomicLong(10);
        when(factorRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            DesignFactor factor = invocation.getArgument(0);
            factor.setId(ids.getAndIncrement());
            factor.getLevels().forEach(level -> level.setId(ids.getAndIncrement()));
            return factor;
        });
        when(configRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(groupRepository.save(any())).thenAnswer(invocation -> {
            Group group = invocation.getArgument(0);
            group.setId(ids.getAndIncrement());
            return group;
        });

        ConfigureFactorial2x2Request request = new ConfigureFactorial2x2Request(
                "Tratamiento", List.of(new MixedFactorLevelRequest("Control", "C"),
                new MixedFactorLevelRequest("Activo", "T")),
                "Intensidad", List.of(new MixedFactorLevelRequest("Baja", "L"),
                new MixedFactorLevelRequest("Alta", "H")), 42L);

        FactorialDesignDTO result = service.configure(1L, request, "owner");

        assertEquals(4, result.cells().size());
        assertEquals(List.of("Control × Baja", "Control × Alta", "Activo × Baja", "Activo × Alta"),
                result.cells().stream().map(cell -> cell.groupName()).toList());
        verify(cellRepository).saveAll(argThat(cells -> ((List<?>) cells).size() == 4));
    }

    @Test
    void analysisCalculatesBothMainEffectsAndInteraction() {
        User owner = new User("owner", "owner@test.dev", UserRole.RESEARCHER);
        Experiment experiment = new Experiment(); experiment.setId(1L); experiment.setOwner(owner);
        experiment.setDesignType(DesignType.FACTORIAL_2X2);
        FactorialDesignConfig config = config(experiment);
        List<FactorialCell> cells = cells(config, experiment);
        Phase phase = new Phase(); phase.setId(5L); phase.setName("Post"); phase.setMeasurementKey("POST");
        Question question = new Question(); question.setId(8L); question.setPhase(phase);
        question.setText("Resultado"); question.setQuestionOrder(1);
        int[] values = {10, 20, 30, 50};
        List<Response> responses = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Enrollment enrollment = new Enrollment(); enrollment.setGroup(cells.get(i).getGroup());
            Response response = new Response(); response.setEnrollment(enrollment); response.setQuestion(question);
            response.setNumericValue(values[i]); responses.add(response);
        }
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "owner")).thenReturn(true);
        when(configRepository.findByExperimentId(1L)).thenReturn(Optional.of(config));
        when(cellRepository.findByConfigExperimentIdOrderByCellOrderAsc(1L)).thenReturn(cells);
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);

        FactorialAnalysisDTO result = service.analysis(1L, "owner");

        assertEquals(4, result.cells().size());
        assertEquals(25.0, result.effects().get(0).factorAMainEffect());
        assertEquals(15.0, result.effects().get(0).factorBMainEffect());
        assertEquals(10.0, result.effects().get(0).interactionEffect());
    }

    private FactorialDesignConfig config(Experiment experiment) {
        FactorialDesignConfig config = new FactorialDesignConfig(); config.setExperiment(experiment); config.setSeed(42L);
        DesignFactor a = factor(experiment, "A", 1, "A0", "A1");
        DesignFactor b = factor(experiment, "B", 2, "B0", "B1");
        config.setFactorA(a); config.setFactorB(b); return config;
    }

    private DesignFactor factor(Experiment experiment, String name, int order, String... codes) {
        DesignFactor factor = new DesignFactor(); factor.setExperiment(experiment); factor.setName(name); factor.setFactorOrder(order);
        for (int i = 0; i < codes.length; i++) {
            FactorLevel level = new FactorLevel(); level.setId((long) order * 10 + i); level.setFactor(factor);
            level.setCode(codes[i]); level.setName(codes[i]); level.setLevelOrder(i + 1); factor.getLevels().add(level);
        }
        return factor;
    }

    private List<FactorialCell> cells(FactorialDesignConfig config, Experiment experiment) {
        List<FactorialCell> result = new java.util.ArrayList<>(); int order = 1;
        for (FactorLevel a : config.getFactorA().getLevels()) for (FactorLevel b : config.getFactorB().getLevels()) {
            Group group = new Group(a.getCode() + b.getCode(), "", null, experiment); group.setId((long) order);
            FactorialCell cell = new FactorialCell(); cell.setConfig(config); cell.setGroup(group);
            cell.setFactorALevel(a); cell.setFactorBLevel(b); cell.setCellOrder(order++); result.add(cell);
        }
        return result;
    }
}
