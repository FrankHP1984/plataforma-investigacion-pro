package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.AffiliationStatus;
import com.research.experimentplatform.model.ExperimentOrganizationLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ExperimentOrganizationLinkRepository extends JpaRepository<ExperimentOrganizationLink, Long> {

    List<ExperimentOrganizationLink> findByExperimentId(Long experimentId);

    // Cola de solicitudes que debe resolver el administrador de una organizacion.
    List<ExperimentOrganizationLink> findByOrganizationIdAndStatus(Long organizationId, AffiliationStatus status);

    // Vinculo vigente entre un experimento y una organizacion: sirve para no permitir dos
    // solicitudes simultaneas a la misma institucion. Una rechazada o retirada si puede
    // volver a solicitarse.
    List<ExperimentOrganizationLink> findByExperimentIdAndOrganizationIdAndStatusIn(
            Long experimentId, Long organizationId, List<AffiliationStatus> statuses);
}
