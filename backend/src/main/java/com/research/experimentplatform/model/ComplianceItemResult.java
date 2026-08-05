package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "compliance_item_results")
@Getter @Setter @NoArgsConstructor
public class ComplianceItemResult {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evaluation_id", nullable = false, updatable = false)
    private ComplianceEvaluation evaluation;

    @Column(name = "standard_item_id", nullable = false, updatable = false)
    private Long standardItemId;

    @Column(name = "item_code_snapshot", nullable = false, length = 100, updatable = false)
    private String itemCodeSnapshot;

    @Column(name = "item_title_snapshot", nullable = false, length = 500, updatable = false)
    private String itemTitleSnapshot;

    @Column(name = "requirement_snapshot", columnDefinition = "text", updatable = false)
    private String requirementSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private ComplianceStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "applicability_decision", nullable = false, length = 20, updatable = false)
    private ApplicabilityDecision applicabilityDecision;

    @Column(name = "applicability_justification", length = 2000, updatable = false)
    private String applicabilityJustification;

    @Column(name = "assessed_by", length = 128, updatable = false)
    private String assessedBy;

    @Column(name = "assessed_at", updatable = false)
    private LocalDateTime assessedAt;
}
