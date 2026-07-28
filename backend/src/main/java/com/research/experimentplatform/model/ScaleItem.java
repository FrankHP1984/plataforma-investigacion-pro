package com.research.experimentplatform.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Un item (pregunta tipo SCALE) que compone una MeasurementScale. "reversed" indica que, para el
// calculo de fiabilidad y puntuacion compuesta, el valor bruto debe invertirse mediante
// question.getMinValue() + question.getMaxValue() - valor (redaccion en sentido contrario).
@Entity
@Table(name = "scale_items", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"scale_id", "question_id"})
})
@Getter
@Setter
@NoArgsConstructor
public class ScaleItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scale_id", nullable = false)
    private MeasurementScale scale;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(nullable = false)
    private boolean reversed = false;

    @Column(nullable = false)
    private Integer itemOrder;

    public ScaleItem(MeasurementScale scale, Question question, boolean reversed, Integer itemOrder) {
        this.scale = scale;
        this.question = question;
        this.reversed = reversed;
        this.itemOrder = itemOrder;
    }
}
