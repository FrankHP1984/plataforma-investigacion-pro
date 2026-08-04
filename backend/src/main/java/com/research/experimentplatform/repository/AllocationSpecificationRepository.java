package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.AllocationPlanStatus;
import com.research.experimentplatform.model.AllocationSpecification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface AllocationSpecificationRepository extends JpaRepository<AllocationSpecification, Long> {
    Optional<AllocationSpecification> findFirstByExperimentIdOrderByVersionDesc(Long experimentId);
    Optional<AllocationSpecification> findFirstByExperimentIdAndStatusOrderByVersionDesc(
            Long experimentId, AllocationPlanStatus status);
    List<AllocationSpecification> findByExperimentIdOrderByVersionDesc(Long experimentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select specification from AllocationSpecification specification " +
            "where specification.id = :id")
    Optional<AllocationSpecification> findByIdForUpdate(@Param("id") Long id);
}
