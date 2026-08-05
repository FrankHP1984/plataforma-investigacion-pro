package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.ExperimentAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ExperimentAuditEventRepository extends JpaRepository<ExperimentAuditEvent, Long> {

    // Historial de un experimento, del cambio mas reciente al mas antiguo.
    List<ExperimentAuditEvent> findByExperimentIdOrderByCreatedAtDesc(Long experimentId);
}
