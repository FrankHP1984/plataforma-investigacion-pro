package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "factor_levels", uniqueConstraints = {
        @UniqueConstraint(name = "uq_factor_level_code", columnNames = {"factor_id", "code"}),
        @UniqueConstraint(name = "uq_factor_level_order", columnNames = {"factor_id", "level_order"})
})
@Getter
@Setter
@NoArgsConstructor
public class FactorLevel {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "factor_id", nullable = false)
    private DesignFactor factor;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 80)
    private String code;

    @Column(name = "level_order", nullable = false)
    private Integer levelOrder;
}
