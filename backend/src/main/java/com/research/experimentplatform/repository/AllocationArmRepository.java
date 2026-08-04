package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.AllocationArm;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AllocationArmRepository extends JpaRepository<AllocationArm, Long> {
    List<AllocationArm> findBySpecificationIdOrderByArmOrderAsc(Long specificationId);
}
