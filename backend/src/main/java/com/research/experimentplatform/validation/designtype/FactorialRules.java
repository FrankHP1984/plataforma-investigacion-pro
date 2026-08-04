package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
public class FactorialRules implements DesignTypeRules {
    private final FactorialDesignConfigRepository configRepository;
    private final FactorialCellRepository cellRepository;
    private final DesignFactorRepository factorRepository;
    private final EnrollmentRepository enrollmentRepository;

    public FactorialRules(FactorialDesignConfigRepository configRepository, FactorialCellRepository cellRepository,
                          DesignFactorRepository factorRepository, EnrollmentRepository enrollmentRepository) {
        this.configRepository = configRepository; this.cellRepository = cellRepository;
        this.factorRepository = factorRepository; this.enrollmentRepository = enrollmentRepository;
    }

    @Override public DesignType type() { return DesignType.FACTORIAL; }
    @Override public boolean isTimeGated() { return true; }

    @Override
    public void validateStructureForActivation(Experiment experiment, List<Phase> phases, List<Group> groups) {
        configRepository.findByExperimentId(experiment.getId())
                .orElseThrow(() -> new BadRequestException("Configura el factorial antes de activarlo"));
        List<DesignFactor> factors = factorRepository.findByExperimentIdOrderByFactorOrderAsc(experiment.getId());
        if (factors.size() < 2 || factors.stream().anyMatch(f -> f.getLevels().size() < 2))
            throw new BadRequestException("El factorial requiere al menos dos factores con dos niveles cada uno");
        int expected = factors.stream().mapToInt(f -> f.getLevels().size()).reduce(1, Math::multiplyExact);
        List<FactorialCell> cells = cellRepository.findByConfigExperimentIdOrderByCellOrderAsc(experiment.getId());
        if (cells.size() != expected || groups.size() != expected
                || cells.stream().anyMatch(cell -> cell.getLevels().size() != factors.size()))
            throw new BadRequestException("La matriz factorial esta incompleta; deben existir " + expected + " celdas");
        if (phases.isEmpty()) throw new BadRequestException("El factorial requiere al menos una fase");
        boolean common = phases.stream().anyMatch(p -> p.getGroup() == null);
        boolean everyCell = cells.stream().allMatch(cell -> phases.stream().anyMatch(p ->
                p.getGroup() != null && p.getGroup().getId().equals(cell.getGroup().getId())));
        if (!common && !everyCell)
            throw new BadRequestException("Crea una fase comun o una fase especifica para cada celda factorial");
    }

    @Override
    public void validateGroupAccess(Phase phase, Enrollment enrollment) {
        if (phase.getGroup() == null) return;
        if (enrollment.getGroup() == null || !phase.getGroup().getId().equals(enrollment.getGroup().getId()))
            throw new BadRequestException(ValidationMessages.FASE_NO_PERTENECE_AL_GRUPO);
    }

    @Override
    public void onParticipantEnrolled(Enrollment enrollment) {
        if (enrollment.getGroup() != null) return;
        FactorialDesignConfig config = configRepository.findByExperimentIdForUpdate(enrollment.getExperiment().getId())
                .orElseThrow(() -> new BadRequestException("Factorial design is not configured"));
        List<FactorialCell> cells = cellRepository.findByConfigExperimentIdOrderByCellOrderAsc(enrollment.getExperiment().getId());
        List<Enrollment> existing = enrollmentRepository.findByExperimentId(enrollment.getExperiment().getId());
        Map<Long, Long> counts = existing.stream().filter(e -> e.getGroup() != null)
                .collect(Collectors.groupingBy(e -> e.getGroup().getId(), Collectors.counting()));
        long minimum = cells.stream().mapToLong(c -> counts.getOrDefault(c.getGroup().getId(), 0L)).min().orElse(0);
        List<FactorialCell> candidates = cells.stream().filter(c -> counts.getOrDefault(c.getGroup().getId(), 0L) == minimum)
                .sorted(Comparator.comparing(FactorialCell::getCellOrder)).toList();
        int selected = Math.floorMod(Long.hashCode(config.getSeed() + existing.size()), candidates.size());
        enrollment.setGroup(candidates.get(selected).getGroup());
    }
}
