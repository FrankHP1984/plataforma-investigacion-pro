package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Entidad/organizacion de investigacion (universidad, departamento, instituto, hospital, empresa...)
// a la que pueden afiliarse investigadores y experimentos (Fase A del plan de "equipos de
// investigadores y organizaciones"). Puede venir precargada desde ROR (Research Organization
// Registry, ror.org) -- en ese caso rorId esta informado y verified=true -- o darse de alta
// manualmente por un investigador, en cuyo caso queda verified=false hasta que Epistelaris
// apruebe a un representante suyo (ver OrganizationVerificationService).
@Entity
@Table(name = "organizations")
@Getter
@Setter
@NoArgsConstructor
public class Organization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 300)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrganizationType type;

    // Identificador ROR (https://ror.org/XXXXXXXXX), unico cuando esta presente. Null para
    // organizaciones dadas de alta manualmente que no existen (todavia) en ROR.
    @Column(name = "ror_id", unique = true, length = 50)
    private String rorId;

    // Permite modelar jerarquias simples, p.ej. un departamento cuyo parent es la universidad.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_organization_id")
    private Organization parentOrganization;

    @Column(name = "country_code", length = 2)
    private String countryCode;

    private String website;

    // true para el catalogo precargado (ROR) o para organizaciones con un representante aprobado
    // por Epistelaris; false para altas manuales pendientes de verificar.
    @Column(nullable = false)
    private boolean verified = false;

    // Cuando y quien de Epistelaris verifico una organizacion dada de alta a mano. Null en las
    // precargadas desde ROR, que nacen verificadas.
    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by_user_id")
    private User verifiedBy;

    // Null si no tiene logo. Sirve tambien de version para invalidar la cache del navegador.
    @Column(name = "logo_updated_at")
    private LocalDateTime logoUpdatedAt;

    // Null para las organizaciones semilla (precargadas por el sistema); informado cuando la
    // organizacion la dio de alta un investigador desde la plataforma.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdBy;

    // Retirada desde el panel de administracion (falsa o duplicada): desaparece del buscador y
    // pierde la verificacion. Si se retiro al fusionarla, mergedInto es la que se conserva.
    @Column(name = "retired_at")
    private LocalDateTime retiredAt;

    @Column(name = "retired_reason", length = 500)
    private String retiredReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "merged_into_organization_id")
    private Organization mergedInto;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public boolean isRetired() {
        return retiredAt != null;
    }

    public Organization(String name, OrganizationType type, String countryCode, boolean verified) {
        this.name = name;
        this.type = type;
        this.countryCode = countryCode;
        this.verified = verified;
    }
}
