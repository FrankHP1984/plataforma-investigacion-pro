package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.CollaboratorRole;
import com.research.experimentplatform.model.CollaboratorStatus;
import com.research.experimentplatform.model.ExperimentCollaborator;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExperimentCollaboratorRepository extends JpaRepository<ExperimentCollaborator, Long> {

    // Vinculo de un investigador concreto con un experimento, sea cual sea su estado. Se busca por
    // supabaseId porque es lo unico que trae el token de autenticacion.
    Optional<ExperimentCollaborator> findByExperimentIdAndUserSupabaseId(Long experimentId, String supabaseId);

    List<ExperimentCollaborator> findByExperimentIdAndStatus(Long experimentId, CollaboratorStatus status);

    List<ExperimentCollaborator> findByExperimentId(Long experimentId);

    boolean existsByExperimentIdAndUserSupabaseIdAndRoleAndStatus(
            Long experimentId, String supabaseId, CollaboratorRole role, CollaboratorStatus status);

    // Invitaciones dirigidas a un investigador ya registrado.
    List<ExperimentCollaborator> findByUserSupabaseIdAndStatus(String supabaseId, CollaboratorStatus status);

    // Invitaciones enviadas a un email que aun no tenia cuenta: se resuelven cuando esa persona
    // se registra y consulta su bandeja.
    List<ExperimentCollaborator> findByInvitedEmailIgnoreCaseAndUserIsNullAndStatus(
            String invitedEmail, CollaboratorStatus status);

    // Vinculo vigente (activo o pendiente) de un email con un experimento, para no invitar dos
    // veces a la misma persona. Cubre tanto al usuario ya registrado como a la invitacion suelta.
    @Query("""
            select c from ExperimentCollaborator c
            where c.experiment.id = :experimentId
              and (lower(c.invitedEmail) = lower(:email) or lower(c.user.email) = lower(:email))
              and c.status in (com.research.experimentplatform.model.CollaboratorStatus.ACTIVE,
                               com.research.experimentplatform.model.CollaboratorStatus.PENDING_INVITE)
            """)
    List<ExperimentCollaborator> findVigenteByExperimentAndEmail(@Param("experimentId") Long experimentId,
                                                                 @Param("email") String email);

    // Un participante es "visible" para un investigador si esta inscrito en algun experimento en
    // cuyo equipo ese investigador figura como colaborador activo (cualquier rol, incluido visor).
    // Complementa la comprobacion historica basada en Experiment.owner.
    @Query("""
            select count(c) > 0 from ExperimentCollaborator c, Enrollment e
            where e.participant.id = :participantId
              and e.experiment.id = c.experiment.id
              and c.user.supabaseId = :supabaseId
              and c.status = com.research.experimentplatform.model.CollaboratorStatus.ACTIVE
            """)
    boolean existsActiveCollaboratorForParticipant(@Param("participantId") Long participantId,
                                                   @Param("supabaseId") String supabaseId);
}
