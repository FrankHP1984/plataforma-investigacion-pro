package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "mixed_design_configs")
@Getter
@Setter
@NoArgsConstructor
public class MixedDesignConfig {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "experiment_id", nullable = false, unique = true)
    private Experiment experiment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "between_factor_id", nullable = false)
    private DesignFactor betweenFactor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "within_factor_id", nullable = false)
    private DesignFactor withinFactor;

    @Enumerated(EnumType.STRING)
    @Column(name = "sequence_method", nullable = false, length = 30)
    private SequenceMethod sequenceMethod;

    @Column(nullable = false)
    private Long seed;

    @Column(name = "balance_within_group", nullable = false)
    private boolean balanceWithinGroup = true;
}
