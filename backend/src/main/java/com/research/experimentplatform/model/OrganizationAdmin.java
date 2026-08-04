package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Quien puede aprobar o rechazar afiliaciones de experimentos en nombre de una organizacion
// (Fase D). Un mismo usuario puede administrar mas de una organizacion, p.ej. alguien del
// vicerrectorado de investigacion.
//
// El catalogo precargado desde ROR nace sin ningun administrador: nadie ha "reclamado" todavia
// esas universidades. La reclamacion por dominio de correo (ver OrganizationAffiliationService)
// es el mecanismo que convierte a un investigador en administrador, apoyandose en la
// verificacion de email que ya hace Supabase.
@Entity
@Table(name = "organization_admins",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_org_admin_organization_user",
                columnNames = {"organization_id", "user_id"}))
@Getter
@Setter
@NoArgsConstructor
public class OrganizationAdmin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrganizationAdminStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public OrganizationAdmin(Organization organization, User user, OrganizationAdminStatus status) {
        this.organization = organization;
        this.user = user;
        this.status = status;
    }

    public boolean isActive() {
        return status == OrganizationAdminStatus.ACTIVE;
    }
}
