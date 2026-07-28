package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// Agrupa varias preguntas tipo SCALE de un experimento en una escala psicometrica (p.ej. una
// subescala de un cuestionario validado) para poder calcular fiabilidad (alfa de Cronbach) y
// una puntuacion compuesta por participante. Ver StatsService.getExperimentReliability.
@Entity
@Table(name = "measurement_scales")
@Getter
@Setter
@NoArgsConstructor
public class MeasurementScale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "experiment_id", nullable = false)
    private Experiment experiment;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "scale", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ScaleItem> items = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public MeasurementScale(String name, Experiment experiment) {
        this.name = name;
        this.experiment = experiment;
    }
}
