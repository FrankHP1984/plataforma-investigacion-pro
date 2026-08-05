package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Una entrada del historial de un experimento (Fase E). Registra quien hizo que y cuando sobre
// el equipo de investigacion y la afiliacion institucional.
//
// Es deliberadamente inmutable en la practica: no hay operaciones de edicion ni borrado sobre
// estas filas. Un registro de auditoria que se puede reescribir no sirve para lo que existe.
//
// El actor se guarda ademas como texto (actorEmail) y no solo como referencia al usuario, para
// que el historial siga siendo legible aunque esa cuenta se elimine mas adelante.
@Entity
@Table(name = "experiment_audit_events")
@Getter
@Setter
@NoArgsConstructor
public class ExperimentAuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experiment_id", nullable = false)
    private Experiment experiment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id")
    private User actor;

    @Column(name = "actor_email", length = 320)
    private String actorEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private ExperimentAuditAction action;

    // Sobre quien o sobre que recayo la accion: el email del colaborador afectado, el nombre de
    // la organizacion... Texto libre porque el historial debe sobrevivir al borrado del objeto.
    @Column(name = "target_label", length = 320)
    private String targetLabel;

    // Detalle legible del cambio, p.ej. "Colaborador -> Visor".
    @Column(length = 500)
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public ExperimentAuditEvent(Experiment experiment, User actor, ExperimentAuditAction action,
                                String targetLabel, String details) {
        this.experiment = experiment;
        this.actor = actor;
        this.actorEmail = actor != null ? actor.getEmail() : null;
        this.action = action;
        this.targetLabel = targetLabel;
        this.details = details;
    }
}
