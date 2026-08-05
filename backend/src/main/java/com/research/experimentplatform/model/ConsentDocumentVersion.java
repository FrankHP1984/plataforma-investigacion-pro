package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "consent_document_versions", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"experiment_id", "version_number"})
})
@Getter
@Setter
@NoArgsConstructor
public class ConsentDocumentVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experiment_id", nullable = false)
    private Experiment experiment;

    /**
     * Scientific protocol in force when this immutable document was published.
     * Nullable only for records created before protocol traceability was introduced.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "protocol_version_id", updatable = false)
    private ProtocolVersion protocolVersion;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, length = 20000)
    private String content;

    @Column(name = "content_sha256", nullable = false, length = 64, updatable = false)
    private String contentSha256;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConsentVersionStatus status;

    @Column(name = "change_reason", length = 1000)
    private String changeReason;

    @Column(name = "requires_reconsent", nullable = false)
    private boolean requiresReconsent;

    @Column(name = "created_by", nullable = false, length = 128, updatable = false)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "published_at", nullable = false, updatable = false)
    private LocalDateTime publishedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (publishedAt == null) publishedAt = now;
    }
}
