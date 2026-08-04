package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.MixedDesignConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MixedDesignConfigRepository extends JpaRepository<MixedDesignConfig, Long> {
    Optional<MixedDesignConfig> findByExperimentId(Long experimentId);
    void deleteByExperimentId(Long experimentId);
}
