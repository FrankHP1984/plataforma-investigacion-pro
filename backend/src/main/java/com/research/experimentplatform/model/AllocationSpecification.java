package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "allocation_specifications", uniqueConstraints =
        @UniqueConstraint(columnNames = {"experiment_id", "version"}))
@Getter
@Setter
@NoArgsConstructor
public class AllocationSpecification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experiment_id", nullable = false)
    private Experiment experiment;

    @Column(nullable = false)
    private Integer version;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private AllocationAlgorithm algorithm;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AllocationPlanStatus status;

    @Column(name = "planned_sample_size", nullable = false)
    private Integer plannedSampleSize;

    @Column(name = "algorithm_version", nullable = false, length = 80)
    private String algorithmVersion;

    @Column(name = "entropy_commitment", length = 64)
    private String entropyCommitment;

    @Column(name = "sequence_digest", length = 64)
    private String sequenceDigest;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "locked_at")
    private LocalDateTime lockedAt;

    @ElementCollection
    @CollectionTable(name = "allocation_block_sizes",
            joinColumns = @JoinColumn(name = "specification_id"))
    @Column(name = "block_size", nullable = false)
    @OrderColumn(name = "size_order")
    private List<Integer> blockSizes = new ArrayList<>();

    @OneToMany(mappedBy = "specification", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("armOrder ASC")
    private List<AllocationArm> arms = new ArrayList<>();

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
