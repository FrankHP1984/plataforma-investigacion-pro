package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.OrganizationVerificationRequest;
import com.research.experimentplatform.model.VerificationRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrganizationVerificationRequestRepository
        extends JpaRepository<OrganizationVerificationRequest, Long> {

    List<OrganizationVerificationRequest> findByUserSupabaseIdOrderByCreatedAtDesc(String supabaseId);

    List<OrganizationVerificationRequest> findByStatusOrderByCreatedAtAsc(VerificationRequestStatus status);

    List<OrganizationVerificationRequest> findByOrganizationId(Long organizationId);

    boolean existsByOrganizationIdAndUserIdAndStatusIn(
            Long organizationId, Long userId, Collection<VerificationRequestStatus> statuses);

    // La solicitud aprobada que respalda a un representante, para poder revocarla.
    Optional<OrganizationVerificationRequest> findFirstByOrganizationIdAndUserIdAndStatus(
            Long organizationId, Long userId, VerificationRequestStatus status);
}
