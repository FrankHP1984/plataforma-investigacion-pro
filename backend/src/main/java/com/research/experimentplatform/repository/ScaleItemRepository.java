package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.ScaleItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScaleItemRepository extends JpaRepository<ScaleItem, Long> {

    List<ScaleItem> findByScaleIdOrderByItemOrderAsc(Long scaleId);

    boolean existsByQuestionId(Long questionId);
}
