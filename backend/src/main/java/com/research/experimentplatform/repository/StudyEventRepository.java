package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.StudyEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudyEventRepository extends JpaRepository<StudyEvent, Long> {
    List<StudyEvent> findByExperimentIdOrderByEventOrderAscIdAsc(Long experimentId);
    List<StudyEvent> findByPhaseIdOrderByEventOrderAsc(Long phaseId);
    Optional<StudyEvent> findByPhaseIdAndWithinLevelId(Long phaseId, Long withinLevelId);
    void deleteByExperimentId(Long experimentId);
}
