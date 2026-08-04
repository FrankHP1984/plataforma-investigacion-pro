package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.FactorialDesignConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface FactorialDesignConfigRepository extends JpaRepository<FactorialDesignConfig, Long> {
    Optional<FactorialDesignConfig> findByExperimentId(Long experimentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select config from FactorialDesignConfig config where config.experiment.id = :experimentId")
    Optional<FactorialDesignConfig> findByExperimentIdForUpdate(@Param("experimentId") Long experimentId);
}
