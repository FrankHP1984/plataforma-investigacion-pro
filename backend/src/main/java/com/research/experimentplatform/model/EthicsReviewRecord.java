package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "ethics_review_records", indexes = {
        @Index(name = "idx_ethics_review_experiment_recorded", columnList = "experiment_id,recorded_at")
})
@Getter
@Setter
@NoArgsConstructor
public class EthicsReviewRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experiment_id", nullable = false, updatable = false)
    private Experiment experiment;

    /** Protocol version submitted to, or covered by, this external review record. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "protocol_version_id", updatable = false)
    private ProtocolVersion protocolVersion;

    @Column(name = "review_body", length = 500, updatable = false)
    private String reviewBody;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40, updatable = false)
    private EthicsReviewStatus status;

    @Column(name = "external_reference", length = 255, updatable = false)
    private String externalReference;

    @Column(name = "submitted_on", updatable = false)
    private LocalDate submittedOn;

    @Column(name = "decision_on", updatable = false)
    private LocalDate decisionOn;

    @Column(name = "expires_on", updatable = false)
    private LocalDate expiresOn;

    @Column(name = "approved_consent_version_number", updatable = false)
    private Integer approvedConsentVersionNumber;

    @Column(length = 4000, updatable = false)
    private String justification;

    @Column(length = 4000, updatable = false)
    private String notes;

    @Column(name = "evidence_reference", length = 2000, updatable = false)
    private String evidenceReference;

    @Column(name = "recorded_by", nullable = false, length = 128, updatable = false)
    private String recordedBy;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private LocalDateTime recordedAt;

    @PrePersist
    void onCreate() {
        if (recordedAt == null) recordedAt = LocalDateTime.now();
    }
}
