package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.FactorialCell;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FactorialCellRepository extends JpaRepository<FactorialCell, Long> {
    List<FactorialCell> findByConfigExperimentIdOrderByCellOrderAsc(Long experimentId);
    Optional<FactorialCell> findByGroupId(Long groupId);
}
