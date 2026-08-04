package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "enrollment_study_events", uniqueConstraints = {
        @UniqueConstraint(name = "uq_enrollment_study_event", columnNames = {"enrollment_id", "study_event_id"}),
        @UniqueConstraint(name = "uq_enrollment_sequence_order", columnNames = {"enrollment_id", "sequence_order"})
})
@Getter
@Setter
@NoArgsConstructor
public class EnrollmentStudyEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enrollment_id", nullable = false)
    private Enrollment enrollment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_event_id", nullable = false)
    private StudyEvent studyEvent;

    @Column(name = "sequence_order", nullable = false)
    private Integer sequenceOrder;

    @Column(name = "sequence_variant", nullable = false)
    private Integer sequenceVariant;
}
