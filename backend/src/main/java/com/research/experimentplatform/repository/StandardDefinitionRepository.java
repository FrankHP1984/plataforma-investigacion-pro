package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.StandardDefinition;
import com.research.experimentplatform.model.StandardDefinitionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StandardDefinitionRepository extends JpaRepository<StandardDefinition, Long> {
    Optional<StandardDefinition> findByCodeAndVersion(String code, String version);
    List<StandardDefinition> findByStatusOrderByCodeAscVersionDesc(StandardDefinitionStatus status);
    List<StandardDefinition> findAllByOrderByCodeAscVersionDesc();
}
