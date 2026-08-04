package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.AllocationSlot;
import com.research.experimentplatform.model.AllocationSlotStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AllocationSlotRepository extends JpaRepository<AllocationSlot, Long> {
    @Query(value = "select * from allocation_slots " +
            "where specification_id = :specificationId and status = 'AVAILABLE' " +
            "order by slot_order asc limit 1 for update skip locked", nativeQuery = true)
    Optional<AllocationSlot> findNextAvailableForUpdate(@Param("specificationId") Long specificationId);

    List<AllocationSlot> findBySpecificationIdOrderBySlotOrderAsc(Long specificationId);
    long countBySpecificationId(Long specificationId);
    long countBySpecificationIdAndStatus(Long specificationId, AllocationSlotStatus status);
}
