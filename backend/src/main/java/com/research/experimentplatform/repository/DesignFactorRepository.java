package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.DesignFactor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DesignFactorRepository extends JpaRepository<DesignFactor, Long> {
    List<DesignFactor> findByExperimentIdOrderByFactorOrderAsc(Long experimentId);
    void deleteByExperimentId(Long experimentId);
}
