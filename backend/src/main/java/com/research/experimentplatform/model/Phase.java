package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "phases")
@Getter
@Setter
@NoArgsConstructor
public class Phase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Integer phaseOrder;

    private LocalDateTime startDate;

    private LocalDateTime endDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "experiment_id", nullable = false)
    private Experiment experiment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private Group group;

    @Enumerated(EnumType.STRING)
    @Column(name = "measurement_role", length = 40)
    private MeasurementRole measurementRole;

    @Column(name = "measurement_key", length = 100)
    private String measurementKey;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "phase_dependencies",
            joinColumns = @JoinColumn(name = "phase_id"),
            inverseJoinColumns = @JoinColumn(name = "prerequisite_phase_id"))
    @OrderBy("phaseOrder ASC, id ASC")
    private Set<Phase> prerequisites = new LinkedHashSet<>();

    @OneToMany(mappedBy = "phase", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Question> questions = new ArrayList<>();

    public Phase(String name, Integer phaseOrder, Experiment experiment) {
        this.name = name;
        this.phaseOrder = phaseOrder;
        this.experiment = experiment;
    }
}
