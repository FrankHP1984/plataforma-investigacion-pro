package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "factorial_design_configs")
@Getter
@Setter
@NoArgsConstructor
public class FactorialDesignConfig {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "experiment_id", nullable = false, unique = true)
    private Experiment experiment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "factor_a_id", nullable = false)
    private DesignFactor factorA;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "factor_b_id", nullable = false)
    private DesignFactor factorB;

    @Column(nullable = false)
    private Long seed;
}
