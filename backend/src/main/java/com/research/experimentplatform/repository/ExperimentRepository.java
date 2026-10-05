package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.ExperimentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ExperimentRepository extends JpaRepository<Experiment, Long> {

    List<Experiment> findByOwnerId(Long ownerId);

    long countByOwnerId(Long ownerId);

    Page<Experiment> findByOwnerId(Long ownerId, Pageable pageable);

    long countByStatus(ExperimentStatus status);

    // Experimentos que el investigador ve en su panel: los suyos (es el owner/PI) y aquellos en
    // cuyo equipo participa como colaborador o visor activo (Fase C). Sin esto, un colaborador
    // tendria permisos sobre un experimento que no aparece en ninguna de sus listas.
    @Query("""
            select e from Experiment e
            where e.owner.supabaseId = :supabaseId
               or exists (select 1 from ExperimentCollaborator c
                          where c.experiment = e
                            and c.user.supabaseId = :supabaseId
                            and c.status = com.research.experimentplatform.model.CollaboratorStatus.ACTIVE)
            """)
    Page<Experiment> findAccessibleBy(@Param("supabaseId") String supabaseId, Pageable pageable);

    @Query("""
            select e.id from Experiment e
            where e.owner.supabaseId = :supabaseId
               or exists (select 1 from ExperimentCollaborator c
                          where c.experiment = e
                            and c.user.supabaseId = :supabaseId
                            and c.status = com.research.experimentplatform.model.CollaboratorStatus.ACTIVE)
            """)
    List<Long> findAccessibleIdsBy(@Param("supabaseId") String supabaseId);
}
