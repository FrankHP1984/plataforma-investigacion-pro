package com.research.experimentplatform.dto;

// itemTotalCorrelation es la correlación item-total corregida (correlación entre este ítem, ya
// invertido si corresponde, y la suma del resto de ítems de la escala). Null si aún no hay
// suficientes respuestas completas (n<3) para calcular una correlación con sentido.
public record ScaleItemStatDTO(Long questionId, String questionText, boolean reversed,
                                Double itemTotalCorrelation) {
}
