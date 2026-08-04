package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.EthicsReviewRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EthicsReviewRecordRepository extends JpaRepository<EthicsReviewRecord, Long> {
    List<EthicsReviewRecord> findByExperimentIdOrderByRecordedAtDescIdDesc(Long experimentId);
}
