package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "design_factors", uniqueConstraints =
        @UniqueConstraint(name = "uq_design_factor_order", columnNames = {"experiment_id", "factor_order"}))
@Getter
@Setter
@NoArgsConstructor
public class DesignFactor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "experiment_id", nullable = false)
    private Experiment experiment;

    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private FactorScope scope;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private FactorRole role;

    @Column(name = "factor_order", nullable = false)
    private Integer factorOrder;

    @OneToMany(mappedBy = "factor", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("levelOrder ASC, id ASC")
    private List<FactorLevel> levels = new ArrayList<>();
}
