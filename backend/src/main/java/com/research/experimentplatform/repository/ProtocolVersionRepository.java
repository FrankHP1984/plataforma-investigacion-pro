package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.ProtocolVersion;
import com.research.experimentplatform.model.ProtocolVersionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProtocolVersionRepository extends JpaRepository<ProtocolVersion, Long> {
    List<ProtocolVersion> findByProtocolIdOrderByVersionNumberDesc(Long protocolId);
    Optional<ProtocolVersion> findFirstByProtocolIdOrderByVersionNumberDesc(Long protocolId);
    boolean existsByProtocolIdAndStatus(Long protocolId, ProtocolVersionStatus status);
    Optional<ProtocolVersion> findFirstByProtocolExperimentIdAndStatusOrderByVersionNumberDesc(
            Long experimentId, ProtocolVersionStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from ProtocolVersion v "
            + "join fetch v.protocol protocol join fetch protocol.experiment "
            + "where v.id = :id")
    Optional<ProtocolVersion> findByIdForUpdate(@Param("id") Long id);
}
