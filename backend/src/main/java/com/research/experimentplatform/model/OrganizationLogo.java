package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Logo de una organizacion. Separado de Organization por el mismo motivo que el documento de
// verificacion: las busquedas del catalogo no deben cargar imagenes.
@Entity
@Table(name = "organization_logos")
@Getter
@Setter
@NoArgsConstructor
public class OrganizationLogo {

    @Id
    @Column(name = "organization_id")
    private Long organizationId;

    @Column(name = "content_type", nullable = false, length = 50)
    private String contentType;

    @Column(nullable = false)
    private byte[] data;

    public OrganizationLogo(Long organizationId, String contentType, byte[] data) {
        this.organizationId = organizationId;
        this.contentType = contentType;
        this.data = data;
    }
}
