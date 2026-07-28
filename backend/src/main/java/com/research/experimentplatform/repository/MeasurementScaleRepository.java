package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.MeasurementScale;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MeasurementScaleRepository extends JpaRepository<MeasurementScale, Long> {

    List<MeasurementScale> findByExperimentId(Long experimentId);
}
