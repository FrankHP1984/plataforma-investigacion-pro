package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "compliance_evidence_links")
@Getter @Setter @NoArgsConstructor
public class ComplianceEvidenceLink {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_result_id", nullable = false, updatable = false)
    private ComplianceItemResult itemResult;

    @Column(name = "entity_type", length = 100, updatable = false)
    private String entityType;
    @Column(name = "entity_id", length = 255, updatable = false)
    private String entityId;
    @Column(length = 2000, updatable = false)
    private String uri;
    @Column(length = 1000, updatable = false)
    private String description;
    @Column(name = "created_by", nullable = false, length = 128, updatable = false)
    private String createdBy;
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist void onCreate() { if (createdAt == null) createdAt = LocalDateTime.now(); }
}
