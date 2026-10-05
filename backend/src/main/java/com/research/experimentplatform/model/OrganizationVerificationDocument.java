package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Contenido del documento firmado de una solicitud de verificacion. Vive en su propia tabla para
// que cargar una solicitud no arrastre el PDF, y para poder llevarlo a un almacenamiento de
// ficheros externo sin tocar el resto del modelo.
@Entity
@Table(name = "organization_verification_documents")
@Getter
@Setter
@NoArgsConstructor
public class OrganizationVerificationDocument {

    @Id
    @Column(name = "request_id")
    private Long requestId;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(nullable = false)
    private byte[] data;

    public OrganizationVerificationDocument(Long requestId, String contentType, byte[] data) {
        this.requestId = requestId;
        this.contentType = contentType;
        this.data = data;
    }
}
