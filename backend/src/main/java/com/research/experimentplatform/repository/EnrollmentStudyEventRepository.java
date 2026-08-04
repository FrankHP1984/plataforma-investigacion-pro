package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.EnrollmentStudyEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnrollmentStudyEventRepository extends JpaRepository<EnrollmentStudyEvent, Long> {
    List<EnrollmentStudyEvent> findByEnrollmentIdOrderBySequenceOrderAsc(Long enrollmentId);
    Optional<EnrollmentStudyEvent> findByEnrollmentIdAndStudyEventId(Long enrollmentId, Long studyEventId);
}
