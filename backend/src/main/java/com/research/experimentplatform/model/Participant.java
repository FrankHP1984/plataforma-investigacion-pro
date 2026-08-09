package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Table(name = "participants")
@Getter
@Setter
@NoArgsConstructor
public class Participant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(length = 500)
    private String bio;

    // Solo tiene valor si este es un participante sintetico creado por el Banco de Pruebas: a
    // que escenario pertenece, para poder resetearlo y regenerarlo sin ambiguedad (ver
    // TestScenarioService.reset). Null para cualquier participante real.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_scenario_id")
    private TestScenario testScenario;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Participant(User user) {
        this.user = user;
    }
}
