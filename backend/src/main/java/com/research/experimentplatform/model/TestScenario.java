package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Registro de un estudio sintetico generado por el Banco de Pruebas (ver
// PLAN_BANCO_DE_PRUEBAS.md). No es solo un puntero al Experiment resultante: guarda que
// plantilla lo genero y con que semilla, para poder reproducir el mismo escenario exactamente
// igual en resetear_escenario, en cualquier momento del desarrollo.
@Entity
@Table(name = "test_scenarios")
@Getter
@Setter
@NoArgsConstructor
public class TestScenario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Slug de la plantilla en testing/scenarios/*.json (p. ej. "pretest-posttest-mindfulness").
    @Column(name = "template_id", nullable = false, length = 100)
    private String templateId;

    @Column(name = "template_version", nullable = false, length = 20)
    private String templateVersion;

    // Semilla del RNG (commons-math3) usado para generar las respuestas. Guardarla permite
    // regenerar el escenario de forma identica tras un reset.
    @Column(name = "random_seed", nullable = false)
    private long randomSeed;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experiment_id", nullable = false, unique = true)
    private Experiment experiment;

    // Cuenta TESTER duena del escenario. Todo lo que el Banco de Pruebas puede tocar (reset,
    // siembra de respuestas diferidas...) esta acotado a experimentos cuyo TestScenario apunta
    // a una cuenta con role=TESTER -- ver TestScenarioService.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_user_id", nullable = false)
    private User owner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TestScenarioStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = TestScenarioStatus.ACTIVO;
        }
    }

    public TestScenario(String templateId, String templateVersion, long randomSeed,
                         Experiment experiment, User owner) {
        this.templateId = templateId;
        this.templateVersion = templateVersion;
        this.randomSeed = randomSeed;
        this.experiment = experiment;
        this.owner = owner;
        this.status = TestScenarioStatus.ACTIVO;
    }
}
