package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Solicitud de un investigador para ser representante verificado de una organizacion (V27).
//
// Reune las tres pruebas que exige Epistelaris: correo institucional confirmado con un codigo,
// documento firmado por la entidad y revision manual de un ADMIN. Solo cuando las dos primeras
// estan completas pasa a UNDER_REVIEW; solo un ADMIN puede llevarla a APPROVED.
@Entity
@Table(name = "organization_verification_requests")
@Getter
@Setter
@NoArgsConstructor
public class OrganizationVerificationRequest {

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
    @Column(nullable = false, length = 30)
    private VerificationRequestStatus status;

    @Column(name = "institutional_email", nullable = false, length = 320)
    private String institutionalEmail;

    @Column(nullable = false, length = 200)
    private String position;

    @Column(length = 200)
    private String department;

    @Column(nullable = false, length = 2000)
    private String justification;

    @Column(name = "profile_url", length = 500)
    private String profileUrl;

    // Solo el hash SHA-256 del codigo: quien lea la base de datos no puede confirmar el correo.
    @Column(name = "email_code_hash", length = 64)
    private String emailCodeHash;

    @Column(name = "email_code_expires_at")
    private LocalDateTime emailCodeExpiresAt;

    @Column(name = "email_code_sent_at")
    private LocalDateTime emailCodeSentAt;

    @Column(name = "email_code_attempts", nullable = false)
    private int emailCodeAttempts = 0;

    @Column(name = "email_verified_at")
    private LocalDateTime emailVerifiedAt;

    @Column(name = "document_filename")
    private String documentFilename;

    @Column(name = "document_size_bytes")
    private Long documentSizeBytes;

    @Column(name = "document_sha256", length = 64)
    private String documentSha256;

    @Column(name = "document_uploaded_at")
    private LocalDateTime documentUploadedAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_user_id")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_note", length = 2000)
    private String reviewNote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "revoked_by_user_id")
    private User revokedBy;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "revoke_reason", length = 2000)
    private String revokeReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public OrganizationVerificationRequest(Organization organization, User user) {
        this.organization = organization;
        this.user = user;
        this.status = VerificationRequestStatus.AWAITING_REQUIREMENTS;
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    public boolean hasDocument() {
        return documentUploadedAt != null;
    }
}
