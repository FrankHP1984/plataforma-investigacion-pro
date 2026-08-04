package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.AllocationAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AllocationAuditEventRepository extends JpaRepository<AllocationAuditEvent, Long> {
    List<AllocationAuditEvent> findBySpecificationIdOrderByOccurredAtAscIdAsc(Long specificationId);
}
