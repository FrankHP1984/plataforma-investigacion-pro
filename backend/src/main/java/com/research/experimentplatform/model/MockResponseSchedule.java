package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Una respuesta pendiente de inyectar en el goteo en vivo del Banco de Pruebas (Fase 3, ver
// PLAN_BANCO_DE_PRUEBAS.md). El valor ya se decide al programar (misma logica de muestreo que la
// siembra inmediata); MockResponseDripService solo la envia via ResponseService.submitResponse
// cuando llega su momento, para que pase por la misma validacion real de siempre.
@Entity
@Table(name = "mock_response_schedule")
@Getter
@Setter
@NoArgsConstructor
public class MockResponseSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_scenario_id", nullable = false)
    private TestScenario testScenario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enrollment_id", nullable = false)
    private Enrollment enrollment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_event_id")
    private StudyEvent studyEvent;

    @Column(name = "scheduled_at", nullable = false)
    private LocalDateTime scheduledAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MockResponseScheduleStatus status;

    // Intentos de inyeccion fallidos acumulados. Ver MockResponseDripService.MAX_ATTEMPTS.
    @Column(nullable = false)
    private int attempts;

    @Column(name = "text_value", length = 2000)
    private String textValue;

    @Column(name = "numeric_value")
    private Integer numericValue;

    @Column(name = "boolean_value")
    private Boolean booleanValue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = MockResponseScheduleStatus.PENDING;
        }
    }
}
