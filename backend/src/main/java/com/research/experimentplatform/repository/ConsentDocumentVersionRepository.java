package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.ConsentDocumentVersion;
import com.research.experimentplatform.model.ConsentVersionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConsentDocumentVersionRepository extends JpaRepository<ConsentDocumentVersion, Long> {
    Optional<ConsentDocumentVersion> findFirstByExperimentIdAndStatus(
            Long experimentId, ConsentVersionStatus status);

    Optional<ConsentDocumentVersion> findFirstByExperimentIdOrderByVersionNumberDesc(Long experimentId);

    List<ConsentDocumentVersion> findByExperimentIdOrderByVersionNumberDesc(Long experimentId);

    boolean existsByExperimentIdAndVersionNumber(Long experimentId, int versionNumber);
}
