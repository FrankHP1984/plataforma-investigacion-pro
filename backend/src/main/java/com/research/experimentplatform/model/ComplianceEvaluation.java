package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "compliance_evaluations")
@Getter @Setter @NoArgsConstructor
public class ComplianceEvaluation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experiment_id", nullable = false, updatable = false)
    private Experiment experiment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "protocol_version_id", nullable = false, updatable = false)
    private ProtocolVersion protocolVersion;

    @Column(name = "standard_definition_id", nullable = false, updatable = false)
    private Long standardDefinitionId;

    @Column(name = "standard_code_snapshot", nullable = false, length = 80, updatable = false)
    private String standardCodeSnapshot;

    @Column(name = "standard_version_snapshot", nullable = false, length = 40, updatable = false)
    private String standardVersionSnapshot;

    @Column(name = "revision_number", nullable = false, updatable = false)
    private int revisionNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "previous_evaluation_id", updatable = false)
    private ComplianceEvaluation previousEvaluation;

    @Column(name = "is_current", nullable = false)
    private boolean current = true;

    @Column(name = "change_reason", length = 1000, updatable = false)
    private String changeReason;

    @Column(name = "created_by", nullable = false, length = 128, updatable = false)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist void onCreate() { if (createdAt == null) createdAt = LocalDateTime.now(); }
}
