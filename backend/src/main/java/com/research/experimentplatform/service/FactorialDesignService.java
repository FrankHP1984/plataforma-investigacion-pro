package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.*;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import com.research.experimentplatform.security.OwnershipChecker;
import com.research.experimentplatform.validation.ExperimentValidator;
import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class FactorialDesignService {
    private final ExperimentRepository experimentRepository;
    private final GroupRepository groupRepository;
    private final DesignFactorRepository factorRepository;
    private final FactorialDesignConfigRepository configRepository;
    private final FactorialCellRepository cellRepository;
    private final ResponseRepository responseRepository;
    private final OwnershipChecker ownershipChecker;
    private final ExperimentValidator experimentValidator;

    public FactorialDesignService(ExperimentRepository experimentRepository, GroupRepository groupRepository,
                                  DesignFactorRepository factorRepository,
                                  FactorialDesignConfigRepository configRepository,
                                  FactorialCellRepository cellRepository, ResponseRepository responseRepository,
                                  OwnershipChecker ownershipChecker, ExperimentValidator experimentValidator) {
        this.experimentRepository = experimentRepository;
        this.groupRepository = groupRepository;
        this.factorRepository = factorRepository;
        this.configRepository = configRepository;
        this.cellRepository = cellRepository;
        this.responseRepository = responseRepository;
        this.ownershipChecker = ownershipChecker;
        this.experimentValidator = experimentValidator;
    }

    @Transactional
    public FactorialDesignDTO configure(Long experimentId, ConfigureFactorial2x2Request request, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to modify this experiment");
        }
        experimentValidator.validateStructureEditable(experiment);
        if (experiment.getDesignType() != DesignType.FACTORIAL_2X2) {
            throw new BadRequestException("Factorial configuration requires FACTORIAL_2X2");
        }
        if (configRepository.findByExperimentId(experimentId).isPresent()) {
            throw new BadRequestException("The factorial structure already exists and is immutable; create a new draft to change it");
        }
        if (!groupRepository.findByExperimentId(experimentId).isEmpty()) {
            throw new BadRequestException("Remove existing groups: factorial cells are generated automatically");
        }
        validateLevels(request.factorALevels(), "A");
        validateLevels(request.factorBLevels(), "B");

        DesignFactor factorA = createFactor(experiment, request.factorAName(), request.factorALevels(), 1);
        DesignFactor factorB = createFactor(experiment, request.factorBName(), request.factorBLevels(), 2);
        factorA = factorRepository.saveAndFlush(factorA);
        factorB = factorRepository.saveAndFlush(factorB);

        FactorialDesignConfig config = new FactorialDesignConfig();
        config.setExperiment(experiment);
        config.setFactorA(factorA);
        config.setFactorB(factorB);
        config.setSeed(request.seed());
        config = configRepository.saveAndFlush(config);

        List<FactorialCell> cells = new ArrayList<>();
        int order = 1;
        for (FactorLevel a : factorA.getLevels()) {
            for (FactorLevel b : factorB.getLevels()) {
                Group group = new Group(a.getName() + " × " + b.getName(),
                        factorA.getName() + "=" + a.getName() + "; " + factorB.getName() + "=" + b.getName(),
                        null, experiment);
                group = groupRepository.save(group);
                FactorialCell cell = new FactorialCell();
                cell.setConfig(config);
                cell.setGroup(group);
                cell.setFactorALevel(a);
                cell.setFactorBLevel(b);
                cell.setCellOrder(order++);
                cells.add(cell);
            }
        }
        cellRepository.saveAll(cells);
        return toDTO(config, cells);
    }

    @Transactional(readOnly = true)
    public FactorialDesignDTO get(Long experimentId) {
        FactorialDesignConfig config = configRepository.findByExperimentId(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Factorial configuration not found"));
        return toDTO(config, cellRepository.findByConfigExperimentIdOrderByCellOrderAsc(experimentId));
    }

    @Transactional(readOnly = true)
    public FactorialAnalysisDTO analysis(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId)) {
            throw new ForbiddenException("You do not have permission to view stats for this experiment");
        }
        if (experiment.getDesignType() != DesignType.FACTORIAL_2X2) {
            return FactorialAnalysisDTO.notApplicable("Este endpoint solo aplica a FACTORIAL_2X2.");
        }
        FactorialDesignConfig config = configRepository.findByExperimentId(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Factorial configuration not found"));
        Map<Long, FactorialCell> cellByGroup = new HashMap<>();
        cellRepository.findByConfigExperimentIdOrderByCellOrderAsc(experimentId)
                .forEach(cell -> cellByGroup.put(cell.getGroup().getId(), cell));

        Map<CellKey, DescriptiveStatistics> values = new LinkedHashMap<>();
        for (Response response : responseRepository.findByExperimentId(experimentId)) {
            if (response.getNumericValue() == null || response.getEnrollment().getGroup() == null) continue;
            FactorialCell cell = cellByGroup.get(response.getEnrollment().getGroup().getId());
            if (cell == null) continue;
            Phase phase = response.getQuestion().getPhase();
            String measurement = phase.getMeasurementKey() != null ? phase.getMeasurementKey() : phase.getName();
            CellKey key = new CellKey(measurement, response.getQuestion().getQuestionOrder(), response.getQuestion().getText(), cell);
            values.computeIfAbsent(key, ignored -> new DescriptiveStatistics()).addValue(response.getNumericValue());
        }
        if (values.isEmpty()) return FactorialAnalysisDTO.notApplicable(
                "Todavia no hay respuestas numericas en las celdas factoriales.");

        List<FactorialCellStatsDTO> cells = values.entrySet().stream().map(entry -> {
            CellKey key = entry.getKey();
            FactorialCell cell = key.cell();
            DescriptiveStatistics stats = entry.getValue();
            return new FactorialCellStatsDTO(key.measurementKey(), key.questionOrder(), key.questionText(), cell.getGroup().getName(),
                    cell.getFactorALevel().getCode(), cell.getFactorALevel().getName(),
                    cell.getFactorBLevel().getCode(), cell.getFactorBLevel().getName(), stats.getN(),
                    round2(stats.getMean()), stats.getN() > 1 ? round2(stats.getStandardDeviation()) : null);
        }).toList();

        Map<OutcomeKey, List<FactorialCellStatsDTO>> byOutcome = new LinkedHashMap<>();
        for (FactorialCellStatsDTO cell : cells) {
            byOutcome.computeIfAbsent(new OutcomeKey(cell.measurementKey(), cell.questionOrder()), ignored -> new ArrayList<>())
                    .add(cell);
        }
        List<FactorialEffectsDTO> effects = new ArrayList<>();
        for (Map.Entry<OutcomeKey, List<FactorialCellStatsDTO>> entry : byOutcome.entrySet()) {
            List<FactorialCellStatsDTO> outcomeCells = entry.getValue();
            if (outcomeCells.size() != 4) continue;
            List<String> aCodes = outcomeCells.stream().map(FactorialCellStatsDTO::factorALevelCode).distinct().sorted().toList();
            List<String> bCodes = outcomeCells.stream().map(FactorialCellStatsDTO::factorBLevelCode).distinct().sorted().toList();
            if (aCodes.size() != 2 || bCodes.size() != 2) continue;
            Map<String, Double> means = new HashMap<>();
            outcomeCells.forEach(c -> means.put(c.factorALevelCode() + "\0" + c.factorBLevelCode(), c.mean()));
            double a0b0 = means.get(aCodes.get(0) + "\0" + bCodes.get(0));
            double a0b1 = means.get(aCodes.get(0) + "\0" + bCodes.get(1));
            double a1b0 = means.get(aCodes.get(1) + "\0" + bCodes.get(0));
            double a1b1 = means.get(aCodes.get(1) + "\0" + bCodes.get(1));
            effects.add(new FactorialEffectsDTO(entry.getKey().measurementKey(), entry.getKey().questionOrder(), outcomeCells.get(0).questionText(),
                    config.getFactorA().getName(), config.getFactorB().getName(),
                    round2(((a1b0 + a1b1) - (a0b0 + a0b1)) / 2.0),
                    round2(((a0b1 + a1b1) - (a0b0 + a1b0)) / 2.0),
                    round2((a1b1 - a1b0) - (a0b1 - a0b0))));
        }
        return new FactorialAnalysisDTO(true,
                "Efectos descriptivos sobre medias de celda; la inferencia requiere un ANOVA o modelo lineal validado.",
                cells, effects);
    }

    private DesignFactor createFactor(Experiment experiment, String name,
                                      List<MixedFactorLevelRequest> requested, int order) {
        DesignFactor factor = new DesignFactor();
        factor.setExperiment(experiment);
        factor.setName(name.trim());
        factor.setScope(FactorScope.BETWEEN_SUBJECTS);
        factor.setRole(FactorRole.TREATMENT);
        factor.setFactorOrder(order);
        for (int i = 0; i < requested.size(); i++) {
            MixedFactorLevelRequest item = requested.get(i);
            FactorLevel level = new FactorLevel();
            level.setFactor(factor);
            level.setName(item.name().trim());
            level.setCode(normalizeCode(item.code()));
            level.setLevelOrder(i + 1);
            factor.getLevels().add(level);
        }
        return factor;
    }

    private void validateLevels(List<MixedFactorLevelRequest> levels, String label) {
        Set<String> codes = new HashSet<>();
        for (MixedFactorLevelRequest level : levels) {
            if (!codes.add(normalizeCode(level.code()))) {
                throw new BadRequestException("Factor " + label + " level codes must be unique");
            }
        }
    }

    private String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_-]", "_");
    }

    private FactorialDesignDTO toDTO(FactorialDesignConfig config, List<FactorialCell> cells) {
        return new FactorialDesignDTO(config.getExperiment().getId(), config.getSeed(),
                factorDTO(config.getFactorA()), factorDTO(config.getFactorB()), cells.stream().map(this::cellDTO).toList());
    }

    private DesignFactorDTO factorDTO(DesignFactor factor) {
        return new DesignFactorDTO(factor.getId(), factor.getName(), factor.getScope(), factor.getRole(),
                factor.getFactorOrder(), factor.getLevels().stream().map(level ->
                new FactorLevelDTO(level.getId(), level.getName(), level.getCode(), level.getLevelOrder(), null)).toList());
    }

    private FactorialCellDTO cellDTO(FactorialCell cell) {
        return new FactorialCellDTO(cell.getId(), cell.getCellOrder(), cell.getGroup().getId(), cell.getGroup().getName(),
                cell.getFactorALevel().getId(), cell.getFactorALevel().getCode(), cell.getFactorALevel().getName(),
                cell.getFactorBLevel().getId(), cell.getFactorBLevel().getCode(), cell.getFactorBLevel().getName());
    }

    private Double round2(double value) { return Math.round(value * 100.0) / 100.0; }
    private record CellKey(String measurementKey, Integer questionOrder, String questionText, FactorialCell cell) {}
    private record OutcomeKey(String measurementKey, Integer questionOrder) {}
}
