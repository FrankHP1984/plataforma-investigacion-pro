package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.OrganizationLogo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OrganizationLogoRepository extends JpaRepository<OrganizationLogo, Long> {
}
