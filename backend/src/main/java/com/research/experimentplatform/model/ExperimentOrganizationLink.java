package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Afiliacion de un experimento a una organizacion, sujeta a aprobacion (Fase D).
//
// La separacion entre "investigador" e "institucion" es deliberada y viene de las politicas de
// datos universitarias revisadas en el plan: el investigador principal puede *solicitar* la
// afiliacion, pero no imponerla. Solo un administrador de esa organizacion puede concederla.
@Entity
@Table(name = "experiment_organization_links")
@Getter
@Setter
@NoArgsConstructor
public class ExperimentOrganizationLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experiment_id", nullable = false)
    private Experiment experiment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AffiliationStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by_user_id")
    private User requestedBy;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private LocalDateTime requestedAt;

    // Quien resolvio la solicitud. Null mientras siga pendiente.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by_user_id")
    private User decidedBy;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @PrePersist
    protected void onCreate() {
        if (requestedAt == null) {
            requestedAt = LocalDateTime.now();
        }
    }

    public ExperimentOrganizationLink(Experiment experiment, Organization organization, User requestedBy) {
        this.experiment = experiment;
        this.organization = organization;
        this.requestedBy = requestedBy;
        this.status = AffiliationStatus.PENDING_APPROVAL;
    }

    public boolean isPending() {
        return status == AffiliationStatus.PENDING_APPROVAL;
    }
}
