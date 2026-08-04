package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "factorial_cell_levels", uniqueConstraints = {
        @UniqueConstraint(name = "uq_factorial_cell_factor", columnNames = {"cell_id", "factor_order"}),
        @UniqueConstraint(name = "uq_factorial_cell_level", columnNames = {"cell_id", "factor_level_id"})
})
@Getter @Setter @NoArgsConstructor
public class FactorialCellLevel {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cell_id", nullable = false)
    private FactorialCell cell;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "factor_level_id", nullable = false)
    private FactorLevel factorLevel;

    @Column(name = "factor_order", nullable = false)
    private Integer factorOrder;
}
