package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.ConsentWithdrawal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConsentWithdrawalRepository extends JpaRepository<ConsentWithdrawal, Long> {
    Optional<ConsentWithdrawal> findByEnrollmentId(Long enrollmentId);
    List<ConsentWithdrawal> findByEnrollmentExperimentIdOrderByWithdrawnAtDesc(Long experimentId);
}
