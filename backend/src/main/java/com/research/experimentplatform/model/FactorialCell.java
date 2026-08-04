package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "factorial_cells", uniqueConstraints = {
        @UniqueConstraint(name = "uq_factorial_cell_group", columnNames = "group_id"),
        @UniqueConstraint(name = "uq_factorial_cell_levels",
                columnNames = {"config_id", "factor_a_level_id", "factor_b_level_id"})
})
@Getter
@Setter
@NoArgsConstructor
public class FactorialCell {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "config_id", nullable = false)
    private FactorialDesignConfig config;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false, unique = true)
    private Group group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "factor_a_level_id", nullable = false)
    private FactorLevel factorALevel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "factor_b_level_id", nullable = false)
    private FactorLevel factorBLevel;

    @Column(name = "cell_order", nullable = false)
    private Integer cellOrder;
}
