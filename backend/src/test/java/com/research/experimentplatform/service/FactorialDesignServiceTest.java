package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ConfigureFactorialRequest;
import com.research.experimentplatform.dto.FactorialFactorRequest;
import com.research.experimentplatform.dto.FactorialDesignDTO;
import com.research.experimentplatform.dto.FactorialAnalysisDTO;
import com.research.experimentplatform.dto.FactorialCellLevelDTO;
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
    void configureCreatesCartesianTwoByThreeCells() {
        User owner = new User("owner", "owner@test.dev", UserRole.RESEARCHER);
        Experiment experiment = new Experiment();
        experiment.setId(1L);
        experiment.setOwner(owner);
        experiment.setStatus(ExperimentStatus.DRAFT);
        experiment.setDesignType(DesignType.FACTORIAL);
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

        ConfigureFactorialRequest request = new ConfigureFactorialRequest(List.of(
                new FactorialFactorRequest("Tratamiento", List.of(new MixedFactorLevelRequest("Control", "C"),
                        new MixedFactorLevelRequest("Activo", "T"))),
                new FactorialFactorRequest("Intensidad", List.of(new MixedFactorLevelRequest("Baja", "L"),
                        new MixedFactorLevelRequest("Media", "M"),
                        new MixedFactorLevelRequest("Alta", "H")))), 42L);

        FactorialDesignDTO result = service.configure(1L, request, "owner");

        assertEquals(6, result.cells().size());
        assertEquals(List.of("C×L", "C×M", "C×H", "T×L", "T×M", "T×H"),
                result.cells().stream().map(cell -> cell.levels().stream()
                        .map(FactorialCellLevelDTO::levelCode).reduce((a, b) -> a + "×" + b).orElseThrow()).toList());
        verify(cellRepository).saveAll(argThat(cells -> ((List<?>) cells).size() == 6));
    }

    @Test
    void configureCreatesCartesianTwoByTwoByTwoCells() {
        Experiment experiment = new Experiment(); experiment.setId(1L); experiment.setStatus(ExperimentStatus.DRAFT);
        experiment.setDesignType(DesignType.FACTORIAL);
        when(experimentRepository.findById(1L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "owner")).thenReturn(true);
        when(configRepository.findByExperimentId(1L)).thenReturn(Optional.empty());
        when(groupRepository.findByExperimentId(1L)).thenReturn(List.of());
        AtomicLong ids = new AtomicLong(100);
        when(factorRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            DesignFactor factor = invocation.getArgument(0); factor.setId(ids.getAndIncrement());
            factor.getLevels().forEach(level -> level.setId(ids.getAndIncrement())); return factor;
        });
        when(configRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(groupRepository.save(any())).thenAnswer(invocation -> {
            Group group = invocation.getArgument(0); group.setId(ids.getAndIncrement()); return group;
        });
        List<MixedFactorLevelRequest> binary = List.of(new MixedFactorLevelRequest("No", "0"),
                new MixedFactorLevelRequest("Si", "1"));
        ConfigureFactorialRequest request = new ConfigureFactorialRequest(List.of(
                new FactorialFactorRequest("A", binary), new FactorialFactorRequest("B", binary),
                new FactorialFactorRequest("C", binary)), 42L);

        FactorialDesignDTO result = service.configure(1L, request, "owner");

        assertEquals(8, result.cells().size());
        result.cells().forEach(cell -> assertEquals(3, cell.levels().size()));
    }

    @Test
    void analysisCalculatesBothMainEffectsAndInteraction() {
        User owner = new User("owner", "owner@test.dev", UserRole.RESEARCHER);
        Experiment experiment = new Experiment(); experiment.setId(1L); experiment.setOwner(owner);
        experiment.setDesignType(DesignType.FACTORIAL);
        FactorialDesignConfig config = config(experiment);
        DesignFactor a = factor(experiment, "A", 1, "A0", "A1");
        DesignFactor b = factor(experiment, "B", 2, "B0", "B1");
        List<FactorialCell> cells = cells(config, experiment, a, b);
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
        when(factorRepository.findByExperimentIdOrderByFactorOrderAsc(1L)).thenReturn(List.of(a, b));
        when(cellRepository.findByConfigExperimentIdOrderByCellOrderAsc(1L)).thenReturn(cells);
        when(responseRepository.findByExperimentId(1L)).thenReturn(responses);

        FactorialAnalysisDTO result = service.analysis(1L, "owner");

        assertEquals(4, result.cells().size());
        assertEquals(25.0, result.mainEffects().get(0).maximumMeanDifference());
        assertEquals(15.0, result.mainEffects().get(1).maximumMeanDifference());
        assertEquals(10.0, result.interactions().get(0).maximumDifferenceInDifferences());
    }

    private FactorialDesignConfig config(Experiment experiment) {
        FactorialDesignConfig config = new FactorialDesignConfig(); config.setExperiment(experiment); config.setSeed(42L);
        return config;
    }

    private DesignFactor factor(Experiment experiment, String name, int order, String... codes) {
        DesignFactor factor = new DesignFactor(); factor.setId((long) order); factor.setExperiment(experiment); factor.setName(name); factor.setFactorOrder(order);
        for (int i = 0; i < codes.length; i++) {
            FactorLevel level = new FactorLevel(); level.setId((long) order * 10 + i); level.setFactor(factor);
            level.setCode(codes[i]); level.setName(codes[i]); level.setLevelOrder(i + 1); factor.getLevels().add(level);
        }
        return factor;
    }

    private List<FactorialCell> cells(FactorialDesignConfig config, Experiment experiment, DesignFactor factorA, DesignFactor factorB) {
        List<FactorialCell> result = new java.util.ArrayList<>(); int order = 1;
        for (FactorLevel a : factorA.getLevels()) for (FactorLevel b : factorB.getLevels()) {
            Group group = new Group(a.getCode() + b.getCode(), "", null, experiment); group.setId((long) order);
            FactorialCell cell = new FactorialCell(); cell.setConfig(config); cell.setGroup(group);
            FactorialCellLevel linkA = new FactorialCellLevel(); linkA.setCell(cell); linkA.setFactorLevel(a); linkA.setFactorOrder(1);
            FactorialCellLevel linkB = new FactorialCellLevel(); linkB.setCell(cell); linkB.setFactorLevel(b); linkB.setFactorOrder(2);
            cell.getLevels().add(linkA); cell.getLevels().add(linkB); cell.setCellOrder(order++); result.add(cell);
        }
        return result;
    }
}
