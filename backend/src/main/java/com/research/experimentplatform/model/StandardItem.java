package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "standard_items", uniqueConstraints = {
        @UniqueConstraint(name = "uq_standard_item_code", columnNames = {"standard_definition_id", "item_code"})
}, indexes = {
        @Index(name = "idx_standard_item_order", columnList = "standard_definition_id,display_order")
})
@Getter
@Setter
@NoArgsConstructor
public class StandardItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "standard_definition_id", nullable = false, updatable = false)
    private StandardDefinition standardDefinition;

    @Column(name = "item_code", nullable = false, length = 40, updatable = false)
    private String itemCode;

    @Column(nullable = false, length = 255, updatable = false)
    private String title;

    @Column(name = "requirement_summary", nullable = false, length = 2000, updatable = false)
    private String requirementSummary;

    @Column(nullable = false, length = 2000, updatable = false)
    private String rationale;

    @Column(nullable = false, length = 120, updatable = false)
    private String section;

    @Column(name = "evidence_expectation", nullable = false, length = 2000, updatable = false)
    private String evidenceExpectation;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_severity", nullable = false, length = 20, updatable = false)
    private StandardItemSeverity defaultSeverity;

    @Column(name = "source_url", nullable = false, length = 1000, updatable = false)
    private String sourceUrl;

    @Column(name = "display_order", nullable = false, updatable = false)
    private Integer displayOrder;
}
