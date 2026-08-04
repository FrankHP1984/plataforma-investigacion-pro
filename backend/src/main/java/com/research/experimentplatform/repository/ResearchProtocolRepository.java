package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.ResearchProtocol;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ResearchProtocolRepository extends JpaRepository<ResearchProtocol, Long> {
    Optional<ResearchProtocol> findByExperimentId(Long experimentId);
    boolean existsByExperimentId(Long experimentId);
}
