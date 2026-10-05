package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.AffiliationStatus;
import com.research.experimentplatform.model.ExperimentOrganizationLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ExperimentOrganizationLinkRepository extends JpaRepository<ExperimentOrganizationLink, Long> {

    List<ExperimentOrganizationLink> findByExperimentId(Long experimentId);

    List<ExperimentOrganizationLink> findByOrganizationId(Long organizationId);

    long countByOrganizationIdAndStatus(Long organizationId, AffiliationStatus status);

    // Cola de solicitudes que debe resolver el administrador de una organizacion.
    List<ExperimentOrganizationLink> findByOrganizationIdAndStatus(Long organizationId, AffiliationStatus status);

    // Vinculo vigente entre un experimento y una organizacion: sirve para no permitir dos
    // solicitudes simultaneas a la misma institucion. Una rechazada o retirada si puede
    // volver a solicitarse.
    List<ExperimentOrganizationLink> findByExperimentIdAndOrganizationIdAndStatusIn(
            Long experimentId, Long organizationId, List<AffiliationStatus> statuses);

    // Entidades que respaldan un experimento ante el participante: afiliacion aprobada por un
    // representante autorizado y organizacion verificada.
    List<ExperimentOrganizationLink> findByExperimentIdAndStatusAndOrganizationVerifiedTrue(
            Long experimentId, AffiliationStatus status);

    // Afiliaciones que aprobo un representante, para anularlas si Epistelaris revoca su
    // autorizacion por suplantacion.
    List<ExperimentOrganizationLink> findByOrganizationIdAndDecidedByIdAndStatus(
            Long organizationId, Long decidedById, AffiliationStatus status);
}
