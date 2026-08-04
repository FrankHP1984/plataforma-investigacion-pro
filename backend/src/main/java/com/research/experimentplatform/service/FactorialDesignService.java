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
    private static final int MAX_CELLS = 36;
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
    public FactorialDesignDTO configure(Long experimentId, ConfigureFactorialRequest request, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId))
            throw new ForbiddenException("You do not have permission to modify this experiment");
        experimentValidator.validateStructureEditable(experiment);
        if (!isFactorial(experiment.getDesignType()))
            throw new BadRequestException("Factorial configuration requires FACTORIAL");
        if (configRepository.findByExperimentId(experimentId).isPresent())
            throw new BadRequestException("The factorial structure already exists and is immutable; create a new draft to change it");
        if (!groupRepository.findByExperimentId(experimentId).isEmpty())
            throw new BadRequestException("Remove existing groups: factorial cells are generated automatically");

        validateFactors(request.factors());
        int cellCount = request.factors().stream().mapToInt(f -> f.levels().size()).reduce(1, Math::multiplyExact);
        if (cellCount > MAX_CELLS)
            throw new BadRequestException("The factorial would create " + cellCount + " cells; the maximum is " + MAX_CELLS);

        List<DesignFactor> factors = new ArrayList<>();
        for (int i = 0; i < request.factors().size(); i++)
            factors.add(factorRepository.saveAndFlush(createFactor(experiment, request.factors().get(i), i + 1)));

        FactorialDesignConfig config = new FactorialDesignConfig();
        config.setExperiment(experiment);
        config.setSeed(request.seed());
        config = configRepository.saveAndFlush(config);

        List<List<FactorLevel>> combinations = new ArrayList<>();
        cartesian(factors, 0, new ArrayList<>(), combinations);
        List<FactorialCell> cells = new ArrayList<>();
        for (int i = 0; i < combinations.size(); i++) {
            List<FactorLevel> combination = combinations.get(i);
            String name = combination.stream().map(FactorLevel::getName).reduce((a, b) -> a + " × " + b).orElseThrow();
            String description = combination.stream().map(level -> level.getFactor().getName() + "=" + level.getName())
                    .reduce((a, b) -> a + "; " + b).orElseThrow();
            Group group = groupRepository.save(new Group(name, description, null, experiment));
            FactorialCell cell = new FactorialCell();
            cell.setConfig(config); cell.setGroup(group); cell.setCellOrder(i + 1);
            for (int factorIndex = 0; factorIndex < combination.size(); factorIndex++) {
                FactorialCellLevel link = new FactorialCellLevel();
                link.setCell(cell); link.setFactorLevel(combination.get(factorIndex)); link.setFactorOrder(factorIndex + 1);
                cell.getLevels().add(link);
            }
            cells.add(cell);
        }
        cellRepository.saveAll(cells);
        return toDTO(config, factors, cells);
    }

    @Transactional(readOnly = true)
    public FactorialDesignDTO get(Long experimentId) {
        FactorialDesignConfig config = configRepository.findByExperimentId(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Factorial configuration not found"));
        return toDTO(config, factorRepository.findByExperimentIdOrderByFactorOrderAsc(experimentId),
                cellRepository.findByConfigExperimentIdOrderByCellOrderAsc(experimentId));
    }

    @Transactional(readOnly = true)
    public FactorialAnalysisDTO analysis(Long experimentId, String supabaseId) {
        Experiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
        if (!ownershipChecker.canModify(experiment, supabaseId))
            throw new ForbiddenException("You do not have permission to view stats for this experiment");
        if (!isFactorial(experiment.getDesignType()))
            return FactorialAnalysisDTO.notApplicable("Este endpoint solo aplica a diseños FACTORIAL.");
        configRepository.findByExperimentId(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Factorial configuration not found"));
        List<DesignFactor> factors = factorRepository.findByExperimentIdOrderByFactorOrderAsc(experimentId);
        List<FactorialCell> configuredCells = cellRepository.findByConfigExperimentIdOrderByCellOrderAsc(experimentId);
        Map<Long, FactorialCell> cellByGroup = new HashMap<>();
        configuredCells.forEach(cell -> cellByGroup.put(cell.getGroup().getId(), cell));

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
        if (values.isEmpty()) return FactorialAnalysisDTO.notApplicable("Todavia no hay respuestas numericas en las celdas factoriales.");

        List<FactorialCellStatsDTO> cells = values.entrySet().stream().map(entry -> {
            CellKey key = entry.getKey(); DescriptiveStatistics stats = entry.getValue();
            return new FactorialCellStatsDTO(key.measurementKey(), key.questionOrder(), key.questionText(),
                    key.cell().getGroup().getName(), levelDTOs(key.cell()), stats.getN(), round2(stats.getMean()),
                    stats.getN() > 1 ? round2(stats.getStandardDeviation()) : null);
        }).toList();

        Map<OutcomeKey, List<FactorialCellStatsDTO>> outcomes = new LinkedHashMap<>();
        cells.forEach(cell -> outcomes.computeIfAbsent(new OutcomeKey(cell.measurementKey(), cell.questionOrder()),
                ignored -> new ArrayList<>()).add(cell));
        List<FactorialMainEffectDTO> mainEffects = new ArrayList<>();
        List<FactorialInteractionDTO> interactions = new ArrayList<>();
        for (Map.Entry<OutcomeKey, List<FactorialCellStatsDTO>> entry : outcomes.entrySet()) {
            List<FactorialCellStatsDTO> outcomeCells = entry.getValue();
            if (outcomeCells.size() != configuredCells.size()) continue;
            String questionText = outcomeCells.get(0).questionText();
            for (DesignFactor factor : factors) {
                LinkedHashMap<String, Double> means = new LinkedHashMap<>();
                for (FactorLevel level : factor.getLevels()) {
                    means.put(level.getCode(), round2(outcomeCells.stream()
                            .filter(cell -> hasLevel(cell, factor.getId(), level.getCode()))
                            .mapToDouble(FactorialCellStatsDTO::mean).average().orElse(Double.NaN)));
                }
                double min = means.values().stream().mapToDouble(Double::doubleValue).min().orElse(0);
                double max = means.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
                mainEffects.add(new FactorialMainEffectDTO(entry.getKey().measurementKey(), entry.getKey().questionOrder(),
                        questionText, factor.getName(), means, round2(max - min)));
            }
            for (int i = 0; i < factors.size(); i++) for (int j = i + 1; j < factors.size(); j++) {
                DesignFactor a = factors.get(i), b = factors.get(j);
                LinkedHashMap<String, Double> grid = new LinkedHashMap<>();
                for (FactorLevel al : a.getLevels()) for (FactorLevel bl : b.getLevels())
                    grid.put(al.getCode() + " × " + bl.getCode(), round2(marginal(outcomeCells, a, al, b, bl)));
                double maximumDid = 0;
                for (int ai = 0; ai < a.getLevels().size(); ai++) for (int aj = ai + 1; aj < a.getLevels().size(); aj++)
                    for (int bi = 0; bi < b.getLevels().size(); bi++) for (int bj = bi + 1; bj < b.getLevels().size(); bj++) {
                        FactorLevel a0 = a.getLevels().get(ai), a1 = a.getLevels().get(aj);
                        FactorLevel b0 = b.getLevels().get(bi), b1 = b.getLevels().get(bj);
                        double did = (marginal(outcomeCells, a, a1, b, b1) - marginal(outcomeCells, a, a1, b, b0))
                                - (marginal(outcomeCells, a, a0, b, b1) - marginal(outcomeCells, a, a0, b, b0));
                        maximumDid = Math.max(maximumDid, Math.abs(did));
                    }
                interactions.add(new FactorialInteractionDTO(entry.getKey().measurementKey(), entry.getKey().questionOrder(),
                        questionText, a.getName(), b.getName(), grid, round2(maximumDid)));
            }
        }
        return new FactorialAnalysisDTO(true,
                "Medias de celda, efectos marginales y no aditividad máxima descriptivos; la inferencia requiere un ANOVA o modelo lineal validado.",
                cells, mainEffects, interactions);
    }

    private boolean isFactorial(DesignType type) { return type == DesignType.FACTORIAL; }

    private void validateFactors(List<FactorialFactorRequest> requested) {
        Set<String> names = new HashSet<>();
        for (FactorialFactorRequest factor : requested) {
            if (!names.add(factor.name().trim().toUpperCase(Locale.ROOT)))
                throw new BadRequestException("Factor names must be unique");
            Set<String> codes = new HashSet<>();
            for (MixedFactorLevelRequest level : factor.levels())
                if (!codes.add(normalizeCode(level.code())))
                    throw new BadRequestException("Level codes must be unique within factor " + factor.name());
        }
    }

    private DesignFactor createFactor(Experiment experiment, FactorialFactorRequest requested, int order) {
        DesignFactor factor = new DesignFactor(); factor.setExperiment(experiment); factor.setName(requested.name().trim());
        factor.setScope(FactorScope.BETWEEN_SUBJECTS); factor.setRole(FactorRole.TREATMENT); factor.setFactorOrder(order);
        for (int i = 0; i < requested.levels().size(); i++) {
            MixedFactorLevelRequest item = requested.levels().get(i); FactorLevel level = new FactorLevel();
            level.setFactor(factor); level.setName(item.name().trim()); level.setCode(normalizeCode(item.code()));
            level.setLevelOrder(i + 1); factor.getLevels().add(level);
        }
        return factor;
    }

    private void cartesian(List<DesignFactor> factors, int index, List<FactorLevel> current,
                           List<List<FactorLevel>> result) {
        if (index == factors.size()) { result.add(List.copyOf(current)); return; }
        for (FactorLevel level : factors.get(index).getLevels()) {
            current.add(level); cartesian(factors, index + 1, current, result); current.remove(current.size() - 1);
        }
    }

    private String normalizeCode(String code) { return code.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_-]", "_"); }

    private FactorialDesignDTO toDTO(FactorialDesignConfig config, List<DesignFactor> factors, List<FactorialCell> cells) {
        return new FactorialDesignDTO(config.getExperiment().getId(), config.getSeed(),
                factors.stream().map(this::factorDTO).toList(), cells.stream().map(this::cellDTO).toList());
    }
    private DesignFactorDTO factorDTO(DesignFactor factor) {
        return new DesignFactorDTO(factor.getId(), factor.getName(), factor.getScope(), factor.getRole(), factor.getFactorOrder(),
                factor.getLevels().stream().map(level -> new FactorLevelDTO(level.getId(), level.getName(), level.getCode(),
                        level.getLevelOrder(), null)).toList());
    }
    private FactorialCellDTO cellDTO(FactorialCell cell) {
        return new FactorialCellDTO(cell.getId(), cell.getCellOrder(), cell.getGroup().getId(), cell.getGroup().getName(), levelDTOs(cell));
    }
    private List<FactorialCellLevelDTO> levelDTOs(FactorialCell cell) {
        return cell.getLevels().stream().map(link -> {
            FactorLevel level = link.getFactorLevel(); DesignFactor factor = level.getFactor();
            return new FactorialCellLevelDTO(factor.getId(), factor.getName(), link.getFactorOrder(),
                    level.getId(), level.getCode(), level.getName());
        }).toList();
    }
    private boolean hasLevel(FactorialCellStatsDTO cell, Long factorId, String code) {
        return cell.levels().stream().anyMatch(level -> level.factorId().equals(factorId) && level.levelCode().equals(code));
    }
    private double marginal(List<FactorialCellStatsDTO> cells, DesignFactor a, FactorLevel al,
                            DesignFactor b, FactorLevel bl) {
        return cells.stream().filter(cell -> hasLevel(cell, a.getId(), al.getCode()) && hasLevel(cell, b.getId(), bl.getCode()))
                .mapToDouble(FactorialCellStatsDTO::mean).average().orElseThrow();
    }
    private Double round2(double value) { return Math.round(value * 100.0) / 100.0; }
    private record CellKey(String measurementKey, Integer questionOrder, String questionText, FactorialCell cell) {}
    private record OutcomeKey(String measurementKey, Integer questionOrder) {}
}
