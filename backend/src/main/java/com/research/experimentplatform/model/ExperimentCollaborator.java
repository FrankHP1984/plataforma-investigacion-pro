package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

// Pertenencia de un investigador al equipo de un experimento (Fase B del plan de "equipos de
// investigadores y organizaciones"). Sustituye conceptualmente al owner unico: el owner pasa a
// ser "el colaborador con rol PRINCIPAL_INVESTIGATOR", del que debe haber exactamente uno activo
// por experimento.
//
// Durante la transicion, Experiment.owner se mantiene como columna fisica y se conserva
// sincronizada con el PI: OwnershipChecker acepta tanto al owner como a los colaboradores
// activos, de modo que ningun experimento ya existente pueda quedarse sin acceso si la fila de
// colaborador faltara. Retirar owner_id del todo es un paso posterior.
@Entity
@Table(name = "experiment_collaborators",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_collaborator_experiment_user",
                columnNames = {"experiment_id", "user_id"}))
@Getter
@Setter
@NoArgsConstructor
public class ExperimentCollaborator {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experiment_id", nullable = false)
    private Experiment experiment;

    // Null mientras la invitacion se dirige a un email que todavia no tiene cuenta en la
    // plataforma: se resuelve al usuario real cuando esa persona se registre y acepte.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    // Email al que se envio la invitacion. Se conserva aunque despues se resuelva el usuario,
    // para poder rastrear a que direccion se invito.
    @Column(name = "invited_email", length = 320)
    private String invitedEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CollaboratorRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CollaboratorStatus status;

    // Quien curso la invitacion. Null para las filas de backfill del PI original, que no
    // provienen de ninguna invitacion sino de la titularidad previa del experimento.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invited_by_user_id")
    private User invitedBy;

    @Column(name = "invited_at", nullable = false, updatable = false)
    private LocalDateTime invitedAt;

    // Momento en que el invitado acepto o rechazo. Null mientras siga PENDING_INVITE.
    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    // Roles CRediT declarados por este investigador (Fase E). Opcionales y sin efecto sobre los
    // permisos: describen que hizo, no que puede hacer. Ver CreditRole.
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "collaborator_credit_roles",
            joinColumns = @JoinColumn(name = "collaborator_id"))
    @Column(name = "credit_role", length = 40)
    @Enumerated(EnumType.STRING)
    private Set<CreditRole> creditRoles = new LinkedHashSet<>();

    @PrePersist
    protected void onCreate() {
        if (invitedAt == null) {
            invitedAt = LocalDateTime.now();
        }
    }

    public ExperimentCollaborator(Experiment experiment, User user, CollaboratorRole role,
                                  CollaboratorStatus status) {
        this.experiment = experiment;
        this.user = user;
        this.role = role;
        this.status = status;
        if (user != null) {
            this.invitedEmail = user.getEmail();
        }
        if (status == CollaboratorStatus.ACTIVE) {
            this.respondedAt = LocalDateTime.now();
        }
    }

    public boolean isActive() {
        return status == CollaboratorStatus.ACTIVE;
    }

    public boolean isPrincipalInvestigator() {
        return role == CollaboratorRole.PRINCIPAL_INVESTIGATOR;
    }

    // Puede editar el diseno del experimento: PI y colaborador, nunca el visor.
    public boolean grantsWriteAccess() {
        return isActive() && role != CollaboratorRole.VIEWER;
    }
}
