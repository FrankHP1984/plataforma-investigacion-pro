package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.StandardItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StandardItemRepository extends JpaRepository<StandardItem, Long> {
    List<StandardItem> findByStandardDefinitionIdOrderByDisplayOrderAsc(Long standardDefinitionId);
    Optional<StandardItem> findByStandardDefinitionIdAndItemCode(Long standardDefinitionId, String itemCode);
    long countByStandardDefinitionId(Long standardDefinitionId);
}
