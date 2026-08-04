package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "consent_acceptances", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"enrollment_id", "consent_version_id"})
})
@Getter
@Setter
@NoArgsConstructor
public class ConsentAcceptance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enrollment_id", nullable = false)
    private Enrollment enrollment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "consent_version_id", nullable = false)
    private ConsentDocumentVersion consentVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ConsentAcceptanceMethod method;

    @Column(name = "accepted_content_sha256", nullable = false, length = 64, updatable = false)
    private String acceptedContentSha256;

    @Column(name = "accepted_at", nullable = false, updatable = false)
    private LocalDateTime acceptedAt;

    @PrePersist
    void onCreate() {
        if (acceptedAt == null) acceptedAt = LocalDateTime.now();
    }
}
