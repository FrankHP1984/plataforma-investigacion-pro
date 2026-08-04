package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "study_events", uniqueConstraints = {
        @UniqueConstraint(name = "uq_study_event_phase_level", columnNames = {"phase_id", "within_level_id"}),
        @UniqueConstraint(name = "uq_study_event_key", columnNames = {"experiment_id", "event_key"})
})
@Getter
@Setter
@NoArgsConstructor
public class StudyEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "experiment_id", nullable = false)
    private Experiment experiment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "phase_id", nullable = false)
    private Phase phase;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "within_level_id", nullable = false)
    private FactorLevel withinLevel;

    @Column(name = "event_key", nullable = false, length = 180)
    private String eventKey;

    @Column(name = "event_order", nullable = false)
    private Integer eventOrder;
}
