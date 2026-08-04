package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.Organization;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    Optional<Organization> findByRorId(String rorId);

    Page<Organization> findByNameContainingIgnoreCase(String name, Pageable pageable);

    boolean existsByRorId(String rorId);
}
