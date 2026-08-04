package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "allocation_slots", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"specification_id", "slot_order"}),
        @UniqueConstraint(columnNames = "enrollment_id")
})
@Getter
@Setter
@NoArgsConstructor
public class AllocationSlot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specification_id", nullable = false)
    private AllocationSpecification specification;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private Group group;

    @Column(name = "slot_order", nullable = false)
    private Integer slotOrder;

    @Column(name = "block_number")
    private Integer blockNumber;

    @Column(name = "block_size")
    private Integer blockSize;

    @Column(name = "position_in_block")
    private Integer positionInBlock;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AllocationSlotStatus status;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enrollment_id")
    private Enrollment enrollment;

    @Column(name = "consumed_at")
    private LocalDateTime consumedAt;
}
