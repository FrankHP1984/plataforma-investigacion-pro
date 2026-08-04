package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.FactorLevel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FactorLevelRepository extends JpaRepository<FactorLevel, Long> {
    List<FactorLevel> findByFactorIdOrderByLevelOrderAsc(Long factorId);
}
