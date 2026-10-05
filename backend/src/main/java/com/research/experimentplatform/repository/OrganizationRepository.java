package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.Organization;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    Optional<Organization> findByRorId(String rorId);

    Page<Organization> findByNameContainingIgnoreCase(String name, Pageable pageable);

    // El catalogo publico no muestra las organizaciones retiradas (falsas o fusionadas).
    Page<Organization> findByRetiredAtIsNull(Pageable pageable);

    Page<Organization> findByRetiredAtIsNullAndNameContainingIgnoreCase(String name, Pageable pageable);

    List<Organization> findByParentOrganizationId(Long parentId);

    boolean existsByRorId(String rorId);
}
