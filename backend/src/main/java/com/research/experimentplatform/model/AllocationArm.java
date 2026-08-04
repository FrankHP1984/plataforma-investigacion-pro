package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "allocation_arms", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"specification_id", "group_id"}),
        @UniqueConstraint(columnNames = {"specification_id", "arm_order"})
})
@Getter
@Setter
@NoArgsConstructor
public class AllocationArm {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specification_id", nullable = false)
    private AllocationSpecification specification;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private Group group;

    @Column(nullable = false)
    private Integer weight;

    @Column(name = "arm_order", nullable = false)
    private Integer armOrder;
}
