package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.OrganizationAdmin;
import com.research.experimentplatform.model.OrganizationAdminStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrganizationAdminRepository extends JpaRepository<OrganizationAdmin, Long> {

    boolean existsByOrganizationIdAndUserSupabaseIdAndStatus(
            Long organizationId, String supabaseId, OrganizationAdminStatus status);

    Optional<OrganizationAdmin> findByOrganizationIdAndUserSupabaseId(Long organizationId, String supabaseId);

    Optional<OrganizationAdmin> findByOrganizationIdAndUserId(Long organizationId, Long userId);

    // Organizaciones que administra un investigador, para su bandeja de solicitudes.
    List<OrganizationAdmin> findByUserSupabaseIdAndStatus(String supabaseId, OrganizationAdminStatus status);

    // Sirve para saber si una organizacion sigue "sin reclamar": mientras no tenga ningun
    // administrador activo, sus solicitudes de afiliacion no puede resolverlas nadie.
    boolean existsByOrganizationIdAndStatus(Long organizationId, OrganizationAdminStatus status);

    List<OrganizationAdmin> findByOrganizationId(Long organizationId);

    long countByOrganizationIdAndStatus(Long organizationId, OrganizationAdminStatus status);
}
